package com.esmile.shop.controller;

import com.esmile.shop.exception.BizException;
import com.esmile.shop.model.UserVO;
import com.esmile.shop.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * @Description 用户资源接口
 * @Date 11/29/2026
 * @Created by nisran
 */
@RestController
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @GetMapping("/api/users/{id}")
    public UserVO get(@PathVariable Long id) {
        return userService.getUser(id);
    }

    @ExceptionHandler(BizException.class)
    public ResponseEntity<Map<String, String>> onBizException(BizException e) {
        return ResponseEntity.status(e.getStatus())
                .body(Map.of("code", e.getCode(), "message", e.getMessage()));
    }
}
