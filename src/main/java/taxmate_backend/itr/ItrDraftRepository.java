package taxmate_backend.itr;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import taxmate_backend.entity.AppUser;
public interface ItrDraftRepository extends JpaRepository<ItrDraft,Long> {
 Optional<ItrDraft> findByIdAndUser(Long id,AppUser user);
 List<ItrDraft> findByUserOrderByUpdatedAtDescIdDesc(AppUser user);
}
