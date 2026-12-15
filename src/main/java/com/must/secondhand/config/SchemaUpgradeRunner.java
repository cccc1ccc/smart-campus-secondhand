package com.must.secondhand.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;

/**
 * Column-type corrections that Hibernate's {@code ddl-auto=update} cannot perform on an existing
 * table.
 *
 * <p>Hibernate 6 mapped the original {@code @Lob byte[]} photo column to {@code tinyblob} on
 * MySQL (255 bytes), so every upload failed on the hosted database. The entity now declares
 * {@code LONGBLOB} for fresh installs; this runner widens the existing column once and is a
 * no-op afterwards. Only MySQL needs it, and it must never stop the application from starting.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class SchemaUpgradeRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SchemaUpgradeRunner.class);

    private final JdbcTemplate jdbc;

    public SchemaUpgradeRunner(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            String product;
            try (var connection = jdbc.getDataSource().getConnection()) {
                product = connection.getMetaData().getDatabaseProductName();
            }
            if (product == null || !product.toLowerCase(Locale.ROOT).contains("mysql")) {
                return;
            }
            List<String> types = jdbc.queryForList(
                    "SELECT DATA_TYPE FROM information_schema.COLUMNS "
                            + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'listing_images' "
                            + "AND COLUMN_NAME = 'data'",
                    String.class);
            if (types.isEmpty()) {
                return;
            }
            String type = types.get(0).toLowerCase(Locale.ROOT);
            if (!type.equals("longblob")) {
                jdbc.execute("ALTER TABLE listing_images MODIFY COLUMN data LONGBLOB NOT NULL");
                log.info("Widened listing_images.data from {} to longblob", type);
            }
        } catch (Exception ex) {
            log.warn("Could not verify the listing_images.data column type: {}", ex.getMessage());
        }
    }
}
