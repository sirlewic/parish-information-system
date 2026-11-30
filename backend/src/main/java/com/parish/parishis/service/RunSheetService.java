package com.parish.parishis.service;

import com.parish.parishis.domain.entity.Notice;
import com.parish.parishis.domain.entity.ScriptureReading;
import com.parish.parishis.domain.entity.Sermon;
import com.parish.parishis.domain.entity.Service;
import com.parish.parishis.domain.entity.ServiceSong;
import com.parish.parishis.domain.enums.NoticeVisibility;
import com.parish.parishis.repository.NoticeRepository;
import com.parish.parishis.repository.ScriptureReadingRepository;
import com.parish.parishis.repository.SermonRepository;
import com.parish.parishis.repository.ServiceRepository;
import com.parish.parishis.repository.ServiceSongRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;

import java.time.format.DateTimeFormatter;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;

/**
 * Gathers everything the Media team needs for one service: readings, songs (titles and hymn numbers only),
 * the sermon title, and the PUBLIC notices running on that date. Members-only and staff-only notices never appear.
 * The system does not project or store lyrics; the Media team copies this into their own slide software.
 */
@org.springframework.stereotype.Service
@RequiredArgsConstructor
public class RunSheetService {

    private final ServiceRepository services;
    private final ScriptureReadingRepository readings;
    private final ServiceSongRepository songs;
    private final SermonRepository sermons;
    private final NoticeRepository notices;

    public record RunSheet(Service service, List<ScriptureReading> readings, List<ServiceSong> songs,
                           Sermon sermon, List<Notice> notices) {

        /** Plain text, for pasting into slide software. */
        public String toText() {
            StringBuilder sb = new StringBuilder();
            sb.append(service.getTitle()).append('\n');
            sb.append(service.getServiceDate().format(DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.ENGLISH)))
              .append(", ").append(service.getStartTime().format(DateTimeFormatter.ofPattern("HH:mm"))).append('\n');
            if (service.getLiturgicalName() != null) {
                sb.append(service.getLiturgicalName()).append('\n');
            }
            if (service.getCollectOfDay() != null) {
                sb.append("\nCOLLECT OF THE DAY\n").append(service.getCollectOfDay()).append('\n');
            }
            if (!readings.isEmpty()) {
                sb.append("\nREADINGS\n");
                readings.forEach(r -> sb.append(r.getReadingLabel()).append(": ").append(r.getBookReference()).append('\n'));
            }
            if (sermon != null) {
                sb.append("\nSERMON\n").append(sermon.getSermonTitle());
                if (sermon.getPreacher() != null) sb.append(" (").append(sermon.getPreacher()).append(')');
                sb.append('\n');
            }
            if (!songs.isEmpty()) {
                sb.append("\nSONGS\n");
                songs.forEach(s -> {
                    sb.append(s.getServiceSlot()).append(": ").append(s.getSongTitle());
                    if (s.getHymnNumber() != null) sb.append(" (Hymn ").append(s.getHymnNumber()).append(')');
                    sb.append('\n');
                });
            }
            if (!notices.isEmpty()) {
                sb.append("\nNOTICES\n");
                notices.forEach(n -> {
                    sb.append("- ").append(n.getTitle()).append('\n');
                    if (n.getBody() != null) sb.append("  ").append(n.getBody().replace("\n", "\n  ")).append('\n');
                });
            }
            return sb.toString();
        }
    }

    @Transactional(readOnly = true)
    public RunSheet build(Integer serviceId) {
        Service s = services.findById(serviceId)
                .orElseThrow(() -> new NoSuchElementException("Service " + serviceId + " not found"));
        return new RunSheet(
                s,
                readings.findByServiceIdOrderBySequenceNo(serviceId),
                songs.findByServiceIdOrderBySequenceNo(serviceId),
                sermons.findByServiceId(serviceId).orElse(null),
                notices.findActive(EnumSet.of(NoticeVisibility.PUBLIC), s.getServiceDate()));
    }
}
