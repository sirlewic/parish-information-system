package com.parish.parishis.repository;

import com.parish.parishis.domain.entity.PersonalNote;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PersonalNoteRepository extends JpaRepository<PersonalNote, Integer> {

    /** One person's notes, most recently changed first. The linked service comes along so the page can show its title. */
    @Query("select n from PersonalNote n left join fetch n.service where n.userId = :userId order by n.updatedAt desc, n.id desc")
    List<PersonalNote> findOwnedBy(@Param("userId") Integer userId);

    /** Only ever finds a note that belongs to the given user, so one person can never reach another's note by guessing an id. */
    @Query("select n from PersonalNote n left join fetch n.service where n.id = :id and n.userId = :userId")
    Optional<PersonalNote> findOwned(@Param("id") Integer id, @Param("userId") Integer userId);
}
