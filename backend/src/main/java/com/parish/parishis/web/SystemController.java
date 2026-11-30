package com.parish.parishis.web;

import com.parish.parishis.domain.enums.AuditAction;
import com.parish.parishis.repository.AuditLogRepository;
import com.parish.parishis.repository.UserRepository;
import com.parish.parishis.security.LoginThrottle;
import com.parish.parishis.security.MfaPolicy;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import javax.sql.DataSource;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Read-only health page for the IT Admin. Shows no parish content. SecurityConfig restricts /system/** to IT_ADMIN.
 */
@Controller
@RequestMapping("/system")
@RequiredArgsConstructor
class SystemController {

    record StaffMfa(String name, String role, boolean on) {
    }

    private final DataSource dataSource;
    private final UserRepository users;
    private final AuditLogRepository audit;
    private final MfaPolicy mfaPolicy;

    @Value("${parish.storage.root}")
    private String uploadRoot;

    @Value("${parish.backup.dir:}")
    private String backupDir;

    @GetMapping
    String view(Model m) {
        m.addAttribute("javaVersion", System.getProperty("java.version"));
        Duration up = Duration.ofMillis(ManagementFactory.getRuntimeMXBean().getUptime());
        m.addAttribute("uptime", up.toDays() + " d " + up.toHoursPart() + " h " + up.toMinutesPart() + " min");
        m.addAttribute("serverTime", LocalDateTime.now());

        String db;
        boolean dbOk;
        try (Connection c = dataSource.getConnection()) {
            dbOk = c.isValid(2);
            db = dbOk ? "Connected (" + c.getMetaData().getDatabaseProductName() + " " + c.getMetaData().getDatabaseProductVersion() + ")"
                    : "Not responding";
        } catch (SQLException e) {
            dbOk = false;
            db = "Not reachable";
        }
        m.addAttribute("db", db);
        m.addAttribute("dbOk", dbOk);

        Path root = Path.of(uploadRoot).toAbsolutePath().normalize();
        m.addAttribute("uploadsSize", megabytes(sizeOf(root)));
        try {
            m.addAttribute("diskFree", megabytes(Files.getFileStore(root.toFile().exists() ? root : root.getRoot()).getUsableSpace()));
        } catch (IOException | RuntimeException e) {
            m.addAttribute("diskFree", "Unknown");
        }

        m.addAttribute("backupConfigured", !backupDir.isBlank());
        m.addAttribute("lastBackup", backupDir.isBlank() ? null : newestFile(Path.of(backupDir)));

        List<Integer> lockedIds = audit.lockedUserIds(AuditAction.LOGIN_FAILED,
                LocalDateTime.now().minus(LoginThrottle.WINDOW), LoginThrottle.MAX_FAILURES);
        m.addAttribute("locked", users.findAllById(lockedIds).stream()
                .map(u -> u.getFullName() + " (" + u.getRole().name().replace('_', ' ') + ")").toList());

        List<StaffMfa> staff = users.findAllByOrderByFullName().stream()
                .filter(u -> mfaPolicy.listedFor(u.getRole()))
                .map(u -> new StaffMfa(u.getFullName(), u.getRole().name().replace('_', ' '), u.isMfaEnabled()))
                .collect(Collectors.toList());
        m.addAttribute("staff", staff);
        m.addAttribute("mfaOff", staff.stream().filter(s -> !s.on()).count());
        return "system/index";
    }

    private static long sizeOf(Path dir) {
        if (!Files.isDirectory(dir)) {
            return 0;
        }
        try (var walk = Files.walk(dir)) {
            return walk.filter(Files::isRegularFile).mapToLong(f -> {
                try {
                    return Files.size(f);
                } catch (IOException e) {
                    return 0;
                }
            }).sum();
        } catch (IOException e) {
            return 0;
        }
    }

    private static LocalDateTime newestFile(Path dir) {
        if (!Files.isDirectory(dir)) {
            return null;
        }
        try (var list = Files.list(dir)) {
            return list.filter(Files::isRegularFile).map(f -> {
                try {
                    return Files.getLastModifiedTime(f).toInstant();
                } catch (IOException e) {
                    return Instant.EPOCH;
                }
            }).max(Comparator.naturalOrder()).map(i -> LocalDateTime.ofInstant(i, ZoneId.systemDefault())).orElse(null);
        } catch (IOException e) {
            return null;
        }
    }

    private static String megabytes(long bytes) {
        return String.format("%,.1f MB", bytes / 1_048_576.0);
    }
}
