package com.parish.parishis.repository;

import com.parish.parishis.domain.entity.ServiceSong;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ServiceSongRepository extends JpaRepository<ServiceSong, Integer> {

    List<ServiceSong> findByServiceIdOrderBySequenceNo(Integer serviceId);

    @Query("select coalesce(max(s.sequenceNo), 0) from ServiceSong s where s.service.id = :sid")
    int maxSequence(@Param("sid") Integer serviceId);
}
