package com.example.invoicing.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class SpaController {

    @GetMapping({
            "/",
            "/customers", "/customers/**",
            "/products", "/products/**",
            "/sales", "/sales/**",
            "/payments", "/payments/**",
            "/purchases", "/purchases/**",
            "/spending", "/spending/**",
            "/settings"
    })
    public String forwardToApplication() {
        return "forward:/index.html";
    }
}
