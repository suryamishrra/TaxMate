package taxmate_backend.dashboard;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import taxmate_backend.entity.AppUser;

/** A single owner-scoped query orders all extant calculation and document events. */
@Service
public class DashboardActivityService {
 private final NamedParameterJdbcTemplate jdbc;
 public DashboardActivityService(NamedParameterJdbcTemplate jdbc) {this.jdbc=jdbc;}
 public record Activity(String kind, long recordId, Instant occurredAt, String label, String detail) {}
 public Map<String,Object> page(AppUser user,String year,int page,String before) {
  if(page<0 || page>10000) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST,"Invalid page");
  String calcYear=year==null || year.isBlank()?"":year;
  // Document records carry no reliably verified FY; they remain year-unassigned.
  String sql="""
    SELECT kind, record_id, occurred_at, label, detail FROM (
      SELECT 'CALCULATION' kind, id record_id, created_at occurred_at, 'Tax estimate saved' label, financial_year detail
        FROM saved_tax_calculations WHERE user_id=:uid AND (:year='' OR financial_year=:year)
      UNION ALL
      SELECT 'RECOMMENDATION', id, created_at, 'Recommendation scenario saved', financial_year FROM saved_tax_recommendations WHERE user_id=:uid AND (:year='' OR financial_year=:year)
      UNION ALL
      SELECT 'UPLOAD', id, uploaded_at, 'Document uploaded', original_name FROM tax_document WHERE user_id=:uid AND uploaded_at IS NOT NULL
      UNION ALL
      SELECT 'OCR', id, extraction_completed_at, 'Document OCR attempt completed', original_name FROM tax_document WHERE user_id=:uid AND extraction_completed_at IS NOT NULL
      UNION ALL
      SELECT 'REVIEW', id, reviewed_at, 'Document ready for review', original_name FROM tax_document WHERE user_id=:uid AND reviewed_at IS NOT NULL AND extraction_status='REVIEW_REQUIRED'
      UNION ALL
      SELECT 'APPROVAL', id, approved_at, 'Salary values approved', original_name FROM tax_document WHERE user_id=:uid AND approved_at IS NOT NULL
      UNION ALL
      SELECT 'REJECTION', id, rejected_at, 'Document review rejected', original_name FROM tax_document WHERE user_id=:uid AND rejected_at IS NOT NULL
    ) events
    """;
  var params=new MapSqlParameterSource().addValue("uid",user.getId()).addValue("year",calcYear).addValue("lim",6);
  if(before!=null && !before.isBlank()) {
   try {
    String[] fields=new String(java.util.Base64.getUrlDecoder().decode(before),java.nio.charset.StandardCharsets.UTF_8).split("\\|",-1);
    if(fields.length!=3 || !java.util.Set.of("CALCULATION","RECOMMENDATION","UPLOAD","OCR","REVIEW","APPROVAL","REJECTION").contains(fields[1])) throw new IllegalArgumentException();
    Instant at=Instant.parse(fields[0]);long id=Long.parseLong(fields[2]);if(id<=0)throw new IllegalArgumentException();
    sql+=" WHERE (occurred_at < :at OR (occurred_at = :at AND (kind > :kind OR (kind = :kind AND record_id < :id))))";
    params.addValue("at",java.sql.Timestamp.from(at)).addValue("kind",fields[1]).addValue("id",id);
   } catch(Exception e) {throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST,"Invalid activity cursor");}
   params.addValue("off",0);
  } else params.addValue("off",page*5);
  sql+=" ORDER BY occurred_at DESC, kind ASC, record_id DESC LIMIT :lim OFFSET :off";
  List<Activity> rows=jdbc.query(sql,params,(rs,i)->new Activity(rs.getString("kind"),rs.getLong("record_id"),rs.getTimestamp("occurred_at").toInstant(),rs.getString("label"),rs.getString("detail")));
  List<Activity> visible=rows.subList(0,Math.min(5,rows.size()));
  String next="";
  if(rows.size()>5 && !visible.isEmpty()) {Activity last=visible.get(visible.size()-1);String raw=last.occurredAt()+"|"+last.kind()+"|"+last.recordId();next=java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes(java.nio.charset.StandardCharsets.UTF_8));}
  return Map.of("items",visible,"hasNext",rows.size()>5,"page",page,"nextCursor",next);
 }
}
