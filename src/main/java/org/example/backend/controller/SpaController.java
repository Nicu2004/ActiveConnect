package org.example.backend.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class SpaController {
    // This regex excludes the /ws path entirely single page app;lication controller
    @GetMapping({
            "/",
            "/{x:^(?!api|ws|oauth2|login)[^.]*}/**/{y:[^.]*}",
            "/{x:^(?!api|ws|oauth2|login)[^.]*}"
    })
    public String spa() {
        return "forward:/index.html";
    }
}