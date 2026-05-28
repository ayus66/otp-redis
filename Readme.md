# OTP Generator with Redis

A Spring Boot REST API that generates and verifies one-time passwords (OTPs) using Redis for storage, automatic expiry, and rate limiting.

## What This Project Demonstrates

| Redis Command | Used For |
|---|---|
| `SET key value EX seconds` | Store OTP with auto-expiry |
| `GET key` | Fetch OTP for verification |
| `DEL key` | Delete OTP after successful verify (one-time use) |
| `INCR key` | Rate limit counter (atomic increment) |
| `EXPIRE key seconds` | Set TTL on rate limit window |
| `TTL key` | Return remaining seconds to caller |

## Tech Stack

- Java 8
- Spring Boot 2.7.18
- Spring Data Redis
- Lettuce (Redis client)
- Redis 7 (via Docker)

## Prerequisites

- Java 8 (Zulu)
- Maven
- Docker

## Getting Started

### 1. Start Redis

```bash
docker run -d --name redis-otp -p 6379:6379 redis:7
```

### 2. Clone the repository

```bash
git clone https://github.com/ayus66/otp-redis.git
cd otp-redis
```

### 3. Run the application

```bash
./mvnw spring-boot:run
```

Or run `OtpApplication.java` directly from IntelliJ.

The server starts on `http://localhost:8080`.

## API Endpoints

### Generate OTP

```
POST /otp/generate?phoneNumber={phone}
```

Generates a 6-digit OTP and stores it in Redis with a 5-minute TTL.

```bash
curl -X POST "http://localhost:8080/otp/generate?phoneNumber=9999999999"
# OTP generated: 482910
```

### Generate OTP with Rate Limiting

```
POST /otp/generate?phoneNumber={phone}&rateLimit=true
```

Same as above but enforces a maximum of 3 requests per phone number per 10 minutes.

```bash
curl -X POST "http://localhost:8080/otp/generate?phoneNumber=9999999999&rateLimit=true"
# 4th request: Too many requests. Try again in 583 seconds.
```

### Verify OTP

```
POST /otp/verify?phoneNumber={phone}&otp={otp}
```

Verifies the OTP against the value stored in Redis. On success, the OTP is deleted immediately (one-time use).

```bash
curl -X POST "http://localhost:8080/otp/verify?phoneNumber=9999999999&otp=482910"
# OTP verified successfully

# Same OTP again:
# Invalid or expired OTP
```

## Project Structure

```
src/main/java/com/demo/otp/
├── OtpApplication.java         # Spring Boot entry point
├── config/
│   └── RedisConfig.java        # RedisTemplate bean with String serializers
├── controller/
│   └── OtpController.java      # REST endpoints
└── service/
    └── OtpService.java         # Redis operations and business logic
src/main/resources/
└── application.properties      # Redis host, port, server port
```

## How It Works

### OTP Generation

```
Client → POST /otp/generate
       → OtpService generates 6-digit code
       → Redis: SET otp:{phone} "482910" EX 300
       → Returns OTP to caller
```

### OTP Verification

```
Client → POST /otp/verify
       → OtpService: GET otp:{phone}
       → Compare with submitted OTP
       → Match: DEL otp:{phone} → return success
       → No match / expired: return error
```

### Rate Limiting

```
Each generate request:
  → INCR otp:ratelimit:{phone}
  → If count == 1: EXPIRE otp:ratelimit:{phone} 600
  → If count > 3: reject with TTL remaining
```

## Inspecting Redis Directly

```bash
docker exec -it redis-otp redis-cli

KEYS otp:*                    # list all OTP keys
GET otp:9999999999            # see stored OTP value
TTL otp:9999999999            # seconds until expiry
KEYS otp:ratelimit:*          # list rate limit keys
TTL otp:ratelimit:9999999999  # seconds until rate limit resets
```