package com.archreview.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnResource;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * When the React build is bundled into the jar (the single-container image in deploy/render),
 * client-side routes such as /requests/12 get the app shell instead of a 404.
 * The API-only image has no index.html, so this controller is not created there.
 */
@Controller
@ConditionalOnResource(resources = "classpath:/static/index.html")
public class SpaFallbackController {
    // Route segments never contain a dot, so files like /assets/index-abc.js still reach the static handler.
    private static final String FIRST = "/{first:(?!api$|actuator$|ws$|swagger-ui$|v3$)[^.]+}";
    private static final String SECOND = "/{second:[^.]+}";
    private static final String THIRD = "/{third:[^.]+}";

    @GetMapping({"/", FIRST, FIRST + SECOND, FIRST + SECOND + THIRD})
    public String app() {
        return "forward:/index.html";
    }
}
