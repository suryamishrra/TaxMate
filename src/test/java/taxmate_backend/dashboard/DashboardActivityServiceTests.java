package taxmate_backend.dashboard;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.JdbcTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import taxmate_backend.entity.AppUser;

@JdbcTest
class DashboardActivityServiceTests {
 @Autowired JdbcTemplate jdbc;
 DashboardActivityService service;
 AppUser owner;
 @BeforeEach void setup(){
  jdbc.execute("create table if not exists saved_tax_calculations(id bigint,user_id bigint,created_at timestamp with time zone,financial_year varchar(20))");
  jdbc.execute("create table if not exists saved_tax_recommendations(id bigint,user_id bigint,created_at timestamp with time zone,financial_year varchar(20))");
  jdbc.execute("create table if not exists tax_document(id bigint,user_id bigint,uploaded_at timestamp with time zone,extraction_completed_at timestamp with time zone,approved_at timestamp with time zone,rejected_at timestamp with time zone,reviewed_at timestamp with time zone,extraction_status varchar(40),original_name varchar(255))");
  jdbc.update("delete from saved_tax_calculations");jdbc.update("delete from saved_tax_recommendations");jdbc.update("delete from tax_document");
  service=new DashboardActivityService(new NamedParameterJdbcTemplate(jdbc));owner=mock(AppUser.class);when(owner.getId()).thenReturn(1L);
 }
 @SuppressWarnings("unchecked") @Test void cursorOrdersTiesAndExcludesOtherUsersAndYears(){
  for(int i=1;i<=8;i++) jdbc.update("insert into saved_tax_calculations values(?,?,timestamp with time zone '2026-01-01 00:00:00+00','FY_2025_26')",i,1);
  jdbc.update("insert into saved_tax_calculations values(99,2,timestamp with time zone '2026-01-02 00:00:00+00','FY_2025_26')");
  jdbc.update("insert into saved_tax_calculations values(98,1,timestamp with time zone '2026-01-02 00:00:00+00','FY_2024_25')");
  var first=service.page(owner,"FY_2025_26",0,null);var rows=(List<DashboardActivityService.Activity>)first.get("items");assertEquals(List.of(8L,7L,6L,5L,4L),rows.stream().map(DashboardActivityService.Activity::recordId).toList());
  var next=service.page(owner,"FY_2025_26",1,(String)first.get("nextCursor"));var later=(List<DashboardActivityService.Activity>)next.get("items");assertEquals(List.of(3L,2L,1L),later.stream().map(DashboardActivityService.Activity::recordId).toList());assertEquals(false,next.get("hasNext"));
 }
 @SuppressWarnings("unchecked") @Test void deletedDocumentDoesNotLeakItsEvents(){
  jdbc.update("insert into tax_document(id,user_id,uploaded_at,original_name) values(7,1,timestamp with time zone '2026-01-01 00:00:00+00','synthetic')");
  assertEquals(1,((List<?>)service.page(owner,null,0,null).get("items")).size());jdbc.update("delete from tax_document where id=7");assertTrue(((List<?>)service.page(owner,null,0,null).get("items")).isEmpty());
 }
}
