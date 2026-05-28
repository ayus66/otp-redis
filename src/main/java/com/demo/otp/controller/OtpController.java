package com.demo.otp.controller;

import com.demo.otp.service.OtpService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/otp")
public class OtpController {

    private final OtpService otpService;

    public OtpController(OtpService otpService) {
        this.otpService = otpService;
    }

    @PostMapping("/generate")
    public ResponseEntity<String> generate(@RequestParam String phoneNumber,
                                           @RequestParam(defaultValue = "false") boolean rateLimit) {
        try {
            String otp = rateLimit
                    ? otpService.generateOtpWithRateLimit(phoneNumber)
                    : otpService.generateOtp(phoneNumber);
            return ResponseEntity.ok("OTP generated: " + otp);
        } catch (RuntimeException e) {
            return ResponseEntity.status(429).body(e.getMessage());
        }
    }

    @PostMapping("/verify")
    public ResponseEntity<String> verify(@RequestParam String phoneNumber,
                                         @RequestParam String otp) {
        boolean valid = otpService.verifyOtp(phoneNumber, otp);
        if (valid) {
            return ResponseEntity.ok("OTP verified successfully");
        }
        return ResponseEntity.badRequest().body("Invalid or expired OTP");
    }
}