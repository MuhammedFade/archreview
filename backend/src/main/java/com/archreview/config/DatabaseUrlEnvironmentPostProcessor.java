package com.archreview.config;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.StringJoiner;
import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.util.StringUtils;

/**
 * Lets {@code DATABASE_URL} be the plain connection string that hosted Postgres providers hand out,
 * such as {@code postgresql://user:pass@host/db?sslmode=require} from Neon, Render or Supabase.
 * It is turned into a JDBC URL plus a username and password. JDBC URLs pass through untouched.
 */
public class DatabaseUrlEnvironmentPostProcessor implements EnvironmentPostProcessor {
    static final String SOURCE_NAME = "databaseUrl";

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        String url = environment.getProperty("DATABASE_URL");
        Map<String, Object> props = convert(url,
                environment.getProperty("DATABASE_USER"), environment.getProperty("DATABASE_PASSWORD"));
        if (!props.isEmpty()) {
            environment.getPropertySources().addFirst(new MapPropertySource(SOURCE_NAME, props));
        }
    }

    /** Returns the datasource properties for a {@code postgres://} URL, or nothing for any other value. */
    static Map<String, Object> convert(String url, String explicitUser, String explicitPassword) {
        Map<String, Object> props = new LinkedHashMap<>();
        if (url == null || !(url.startsWith("postgres://") || url.startsWith("postgresql://"))) {
            return props;
        }
        URI uri = URI.create(url.trim());
        StringBuilder jdbc = new StringBuilder("jdbc:postgresql://").append(uri.getHost());
        if (uri.getPort() != -1) {
            jdbc.append(':').append(uri.getPort());
        }
        jdbc.append(StringUtils.hasText(uri.getRawPath()) ? uri.getRawPath() : "/");
        String query = jdbcQuery(uri.getRawQuery());
        if (!query.isEmpty()) {
            jdbc.append('?').append(query);
        }
        props.put("spring.datasource.url", jdbc.toString());

        String user = explicitUser;
        String password = explicitPassword;
        String userInfo = uri.getRawUserInfo();
        if (userInfo != null) {
            int colon = userInfo.indexOf(':');
            String urlUser = decode(colon < 0 ? userInfo : userInfo.substring(0, colon));
            String urlPassword = colon < 0 ? null : decode(userInfo.substring(colon + 1));
            if (!StringUtils.hasText(user)) user = urlUser;
            if (!StringUtils.hasText(password)) password = urlPassword;
        }
        if (StringUtils.hasText(user)) props.put("spring.datasource.username", user);
        if (password != null) props.put("spring.datasource.password", password);
        return props;
    }

    /** The PostgreSQL JDBC driver spells one libpq option differently. */
    private static String jdbcQuery(String rawQuery) {
        if (!StringUtils.hasText(rawQuery)) {
            return "";
        }
        StringJoiner out = new StringJoiner("&");
        for (String pair : rawQuery.split("&")) {
            if (pair.startsWith("channel_binding=")) {
                out.add("channelBinding=" + pair.substring("channel_binding=".length()));
            } else if (!pair.isEmpty()) {
                out.add(pair);
            }
        }
        return out.toString();
    }

    private static String decode(String value) {
        return URLDecoder.decode(value, StandardCharsets.UTF_8);
    }
}
