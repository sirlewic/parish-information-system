package com.parish.parishis.service;

import com.parish.parishis.domain.entity.ScriptureReading;
import com.parish.parishis.domain.entity.Sermon;
import com.parish.parishis.domain.entity.Service;
import com.parish.parishis.domain.entity.ServiceSong;
import com.parish.parishis.domain.entity.User;
import com.parish.parishis.domain.enums.ServiceStatus;
import com.parish.parishis.repository.ScriptureReadingRepository;
import com.parish.parishis.repository.SermonRepository;
import com.parish.parishis.repository.ServiceRepository;
import com.parish.parishis.repository.ServiceSongRepository;
import com.parish.parishis.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

/**
 * Read-only access to services for the screens that only show them: the public list and pages,
 * the staff list, the landing page and the dashboard. Changing a service is ServiceOrderService's job.
 * (Named ServiceBrowseService because "Service" is the entity for the services table.)
 */
@org.springframework.stereotype.Service
@RequiredArgsConstructor
public class ServiceBrowseService {

    private static final int PUBLIC_PAGE_SIZE = 12;
    private static final int STAFF_PAGE_SIZE = 20;
    private static final int MAX_SEARCH_LENGTH = 60;

    private final ServiceRepository services;
    private final ScriptureReadingRepository readings;
    private final ServiceSongRepository songs;
    private final SermonRepository sermons;
    private final UserRepository users;

    /** Removes the characters that LIKE treats as wildcards, so a visitor typing them searches for the characters themselves. */
    public static String cleanSearch(String q) {
        String term = q == null ? "" : q.replaceAll("[%_\\\\]", "").trim();
        return term.length() > MAX_SEARCH_LENGTH ? term.substring(0, MAX_SEARCH_LENGTH) : term;
    }

    /** Published services only. term must already have gone through cleanSearch. */
    @Transactional(readOnly = true)
    public Page<Service> search(String term, String type, int year, int page) {
        return services.searchPublished(term, type.trim(), Math.max(year, 0), PageRequest.of(Math.max(page, 0), PUBLIC_PAGE_SIZE));
    }

    @Transactional(readOnly = true)
    public List<String> publishedTypes() {
        return services.publishedTypes();
    }

    @Transactional(readOnly = true)
    public List<Integer> publishedYears() {
        return services.publishedYears();
    }

    /** One published service. A draft is "not found" to everyone who asks through here. */
    @Transactional(readOnly = true)
    public Service published(Integer id) {
        return services.findById(id)
                .filter(s -> s.getStatus() == ServiceStatus.PUBLISHED)
                .orElseThrow(() -> new NoSuchElementException("No published service " + id));
    }

    /** The next five published services from today. */
    @Transactional(readOnly = true)
    public List<Service> upcoming() {
        return services.findTop5ByStatusAndServiceDateGreaterThanEqualOrderByServiceDateAscStartTimeAsc(
                ServiceStatus.PUBLISHED, LocalDate.now());
    }

    /** The staff list: every status, newest first. */
    @Transactional(readOnly = true)
    public Page<Service> staffList(int page) {
        return services.findAllByOrderByServiceDateDescStartTimeDesc(PageRequest.of(Math.max(page, 0), STAFF_PAGE_SIZE));
    }

    @Transactional(readOnly = true)
    public List<ScriptureReading> readings(Integer serviceId) {
        return readings.findByServiceIdOrderBySequenceNo(serviceId);
    }

    @Transactional(readOnly = true)
    public List<ServiceSong> songs(Integer serviceId) {
        return songs.findByServiceIdOrderBySequenceNo(serviceId);
    }

    @Transactional(readOnly = true)
    public Optional<Sermon> sermonOf(Integer serviceId) {
        return sermons.findByServiceId(serviceId);
    }

    /** A person's name for display, or the fallback if the account is gone. */
    @Transactional(readOnly = true)
    public String nameOf(Integer userId, String fallback) {
        return userId == null ? null : users.findById(userId).map(User::getFullName).orElse(fallback);
    }
}
