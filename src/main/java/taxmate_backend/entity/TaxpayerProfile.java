package taxmate_backend.entity;

import jakarta.persistence.*;
import java.time.LocalDate;

@Entity public class TaxpayerProfile {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @OneToOne(optional=false) @JoinColumn(name="user_id",unique=true) private AppUser user;
 @Column(nullable=false) private String fullName; @Column(length=10) private String pan;
 private LocalDate dateOfBirth; private String taxpayerType; private String residentialStatus; private String occupation; private String incomeType; private String phone;
 protected TaxpayerProfile(){} public TaxpayerProfile(AppUser u){user=u;}
 public void update(String n,String p,LocalDate d,String tt,String rs,String o,String it,String ph){fullName=n;pan=p==null?null:p.toUpperCase();dateOfBirth=d;taxpayerType=tt;residentialStatus=rs;occupation=o;incomeType=it;phone=ph;}
 public Long getId(){return id;} public AppUser getUser(){return user;} public String getFullName(){return fullName;} public String getPan(){return pan;} public LocalDate getDateOfBirth(){return dateOfBirth;} public String getTaxpayerType(){return taxpayerType;} public String getResidentialStatus(){return residentialStatus;} public String getOccupation(){return occupation;} public String getIncomeType(){return incomeType;} public String getPhone(){return phone;}
}
