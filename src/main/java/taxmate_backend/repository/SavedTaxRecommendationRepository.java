package taxmate_backend.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import taxmate_backend.entity.SavedTaxRecommendation;

public interface SavedTaxRecommendationRepository extends JpaRepository<SavedTaxRecommendation, Long> {}
