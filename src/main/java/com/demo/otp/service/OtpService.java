package com.demo.otp.service;

import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.Random;
import java.util.concurrent.TimeUnit;

@Service
public class OtpService {

    private final RedisTemplate<String, String> redisTemplate;

    public OtpService(RedisTemplate<String, String> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    public String generateOtp(String phoneNumber) {
        String otp = String.format("%06d", new Random().nextInt(999999));
        String key = "otp:" + phoneNumber;

        // SET otp:9999999999 "123456" EX 300
        redisTemplate.opsForValue().set(key, otp, 5, TimeUnit.MINUTES);

        return otp;
    }

    public String generateOtpWithRateLimit(String phoneNumber) {
        String rateLimitKey = "otp:ratelimit:" + phoneNumber;

        // INCR returns the new value after incrementing
        Long requestCount = redisTemplate.opsForValue().increment(rateLimitKey);

        if (requestCount == 1) {
            // First request — set the 10 min expiry window
            redisTemplate.expire(rateLimitKey, 10, TimeUnit.MINUTES);
        }

        if (requestCount > 3) {
            Long ttl = redisTemplate.getExpire(rateLimitKey, TimeUnit.SECONDS);
            throw new RuntimeException("Too many OTP requests. Try again in " + ttl + " seconds.");
        }

        String otp = String.format("%06d", new Random().nextInt(999999));
        redisTemplate.opsForValue().set("otp:" + phoneNumber, otp, 5, TimeUnit.MINUTES);
        return otp;
    }

    public boolean verifyOtp(String phoneNumber, String otp) {
        String key = "otp:" + phoneNumber;

        // GET otp:9999999999
        String storedOtp = redisTemplate.opsForValue().get(key);

        if (storedOtp != null && storedOtp.equals(otp)) {
            // DEL otp:9999999999  → one-time use
            redisTemplate.delete(key);
            return true;
        }

        return false;
    }
}