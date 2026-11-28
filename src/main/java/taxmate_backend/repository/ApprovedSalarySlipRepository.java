package taxmate_backend.repository;
import java.util.Optional; import org.springframework.data.jpa.repository.JpaRepository; import taxmate_backend.entity.*;
@org.springframework.transaction.annotation.Transactional(readOnly=true) public interface ApprovedSalarySlipRepository extends JpaRepository<ApprovedSalarySlip,Long>{Optional<ApprovedSalarySlip> findByDocument(TaxDocument document);
 @org.springframework.data.jpa.repository.Query("select s from ApprovedSalarySlip s join fetch s.document d where d.user = :user and s.approvedBy = :user")
 java.util.List<ApprovedSalarySlip> findAllOwned(@org.springframework.data.repository.query.Param("user") AppUser user);}
