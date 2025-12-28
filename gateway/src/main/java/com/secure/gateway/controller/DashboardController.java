package com.secure.gateway.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Controller to serve the dashboard HTML page
 */
@Controller
public class DashboardController {

    /**
     * Serve the main dashboard page
     */
    @GetMapping("/dashboard")
    public String dashboard() {
        return "dashboard";
    }

    /**
     * Redirect root to dashboard
     */
    @GetMapping("/")
    public String index() {
        return "redirect:/dashboard";
    }
}