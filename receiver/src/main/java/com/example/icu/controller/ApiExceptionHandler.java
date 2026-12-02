package com.example.icu.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;

/** REST API 的錯誤處理：資料驗證失敗時回傳 400 與錯誤訊息，而不是 500。 */
@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> handleInvalidInput(IllegalArgumentException exception) {
        String message = exception.getMessage() == null ? "invalid request" : exception.getMessage();
        return ResponseEntity.badRequest().body(Map.of("error", message));
    }
}
