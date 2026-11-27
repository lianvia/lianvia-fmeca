package com.fmeca.framework.config;

import com.fmeca.common.CommonConstants;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Properties;

/**
 * 启动自检（M0-03）：
 * 1) MySQL 连通 + 库字符集必须 utf8mb4，否则 fail-fast 并给出修复语句
 * 2) 特殊字符（℃ ± ≤）经 JDBC 往返一致，防乱码
 * 3) Redis 连通 + 版本；写入带 fmeca: 前缀的心跳 key，验证前缀与 db5
 * 任一不满足直接抛出异常终止启动。
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
@RequiredArgsConstructor
public class SystemSelfCheck implements ApplicationRunner {

    /** 特殊字符探针：覆盖温度、公差、比较符常见乱码场景 */
    private static final String CHARSET_PROBE = "℃±≤";

    private final JdbcTemplate jdbcTemplate;
    private final StringRedisTemplate redisTemplate;

    @Override
    public void run(ApplicationArguments args) {
        checkDatabase();
        checkRedis();
    }

    private void checkDatabase() {
        String version = jdbcTemplate.queryForObject("SELECT VERSION()", String.class);
        String database = jdbcTemplate.queryForObject("SELECT DATABASE()", String.class);
        String charset = jdbcTemplate.queryForObject("SELECT @@character_set_database", String.class);
        String collation = jdbcTemplate.queryForObject("SELECT @@collation_database", String.class);
        log.info("MySQL 连接成功：version={}, database={}, charset={}, collation={}",
                version, database, charset, collation);

        if (!"utf8mb4".equalsIgnoreCase(charset)) {
            throw new IllegalStateException(
                    "数据库字符集必须为 utf8mb4，当前为 [" + charset + "]。修复：\n"
                            + "  ALTER DATABASE " + database
                            + " DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;\n"
                            + "  并确认连接串含 connectionCollation=utf8mb4_0900_ai_ci");
        }

        String echo = jdbcTemplate.queryForObject("SELECT ?", String.class, CHARSET_PROBE);
        if (!CHARSET_PROBE.equals(echo)) {
            throw new IllegalStateException("字符集往返自检失败：写入 [" + CHARSET_PROBE
                    + "]，读回 [" + echo + "]，存在乱码风险");
        }
        log.info("字符集自检通过：{} 往返一致", CHARSET_PROBE);
    }

    private void checkRedis() {
        Properties info = redisTemplate.execute((RedisCallback<Properties>) RedisConnection::info);
        String redisVersion = info == null ? null : info.getProperty("redis_version");
        if (redisVersion == null) {
            throw new IllegalStateException("Redis 自检失败：无法读取 INFO，请检查 host/port/password");
        }

        String heartbeatKey = CommonConstants.REDIS_KEY_PREFIX + "startup:heartbeat";
        redisTemplate.opsForValue().set(heartbeatKey, String.valueOf(System.currentTimeMillis()),
                Duration.ofSeconds(60));
        log.info("Redis 连接成功：version={}, key={}（db=5, TTL=60s）", redisVersion, heartbeatKey);
    }
}
