package taxmate_backend.itr;
import jakarta.persistence.*;
import java.time.Instant;
import taxmate_backend.entity.AppUser;
import taxmate_backend.entity.SavedTaxCalculation;

@Entity @Table(name="itr_preparation_drafts", indexes=@Index(name="idx_itr_draft_owner_updated",columnList="user_id,updated_at"))
public class ItrDraft {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="user_id",nullable=false) private AppUser user;
 @ManyToOne(fetch=FetchType.LAZY,optional=false) @JoinColumn(name="calculation_id",nullable=false) private SavedTaxCalculation calculation;
 @Column(nullable=false,columnDefinition="text") private String dataJson;
 @Column(nullable=false,length=30) private String schemaVersion="itr-draft-v1";
 @Version @Column(nullable=false) private long version;
 @Column(nullable=false) private Instant createdAt=Instant.now();
 @Column(name="updated_at",nullable=false) private Instant updatedAt=Instant.now();
 protected ItrDraft(){}
 ItrDraft(AppUser user,SavedTaxCalculation calculation,String data){this.user=user;this.calculation=calculation;this.dataJson=data;}
 void update(SavedTaxCalculation calculation,String data){this.calculation=calculation;this.dataJson=data;updatedAt=Instant.now();}
 public Long getId(){return id;} public AppUser getUser(){return user;} public SavedTaxCalculation getCalculation(){return calculation;} public String getDataJson(){return dataJson;} public long getVersion(){return version;} public String getSchemaVersion(){return schemaVersion;} public Instant getCreatedAt(){return createdAt;} public Instant getUpdatedAt(){return updatedAt;}
}
