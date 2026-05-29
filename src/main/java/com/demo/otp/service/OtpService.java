package com.demo.otp.service;

import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.Random;
import java.util.concurrent.TimeUnit;

@Service
public class OtpService {

    private final RedisTemplate<String, String> redisTemplate;
    private final TwilioSmsService twilioSmsService;

    public OtpService(RedisTemplate<String, String> redisTemplate,
                      TwilioSmsService twilioSmsService) {
        this.redisTemplate = redisTemplate;
        this.twilioSmsService = twilioSmsService;
    }

    public String generateOtp(String phoneNumber) {
        String otp = String.format("%06d", new Random().nextInt(999999));
        String key = "otp:" + phoneNumber;

        // Redis stores OTP with 5 min TTL
        redisTemplate.opsForValue().set(key, otp, 5, TimeUnit.MINUTES);

        // Twilio just delivers the SMS
        twilioSmsService.sendSms(phoneNumber, otp);

        return "OTP sent to " + phoneNumber;
    }

    public String generateOtpWithRateLimit(String phoneNumber) {
        String rateLimitKey = "otp:ratelimit:" + phoneNumber;

        Long requestCount = redisTemplate.opsForValue().increment(rateLimitKey);

        if (requestCount == 1) {
            redisTemplate.expire(rateLimitKey, 10, TimeUnit.MINUTES);
        }

        if (requestCount > 3) {
            Long ttl = redisTemplate.getExpire(rateLimitKey, TimeUnit.SECONDS);
            throw new RuntimeException("Too many requests. Try again in " + ttl + " seconds.");
        }

        return generateOtp(phoneNumber);
    }

    public boolean verifyOtp(String phoneNumber, String otp) {
        String key = "otp:" + phoneNumber;
        String storedOtp = redisTemplate.opsForValue().get(key);

        if (storedOtp != null && storedOtp.equals(otp)) {
            redisTemplate.delete(key);
            return true;
        }
        return false;
    }
}