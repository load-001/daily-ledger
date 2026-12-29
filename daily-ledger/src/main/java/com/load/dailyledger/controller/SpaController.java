package com.load.dailyledger.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

// 前端 SPA 页面路由都转发到 index.html，刷新页面不会 404
@Controller
public class SpaController {

    @GetMapping({"/", "/login", "/expenses", "/reports", "/feedback", "/admin"})
    public String index() {
        return "forward:/index.html";
    }
}