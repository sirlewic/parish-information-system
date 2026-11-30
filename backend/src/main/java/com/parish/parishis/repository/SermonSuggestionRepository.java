package com.parish.parishis.repository;

import com.parish.parishis.domain.entity.*;
import com.parish.parishis.domain.enums.*;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SermonSuggestionRepository extends JpaRepository<SermonSuggestion, Integer> {

    List<SermonSuggestion> findBySermonIdAndStatusOrderBySubmittedAtDesc(Integer sermonId, SuggestionStatus status);

    List<SermonSuggestion> findByStatusOrderBySubmittedAtAsc(SuggestionStatus status);

    List<SermonSuggestion> findBySermonIdAndUserIdAndStatusOrderBySubmittedAtDesc(Integer sermonId, Integer userId, SuggestionStatus status);

    long countBySermonIdAndUserIdAndStatus(Integer sermonId, Integer userId, SuggestionStatus status);

    long countByStatus(SuggestionStatus status);
}
