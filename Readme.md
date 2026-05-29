# OTP Generator with Redis + Twilio

A Spring Boot REST API that generates and verifies one-time passwords (OTPs) using Redis for storage, expiry, and rate limiting — with real SMS delivery via Twilio.

## Architecture

```
POST /otp/generate
  → Redis: rate limit check (INCR + EXPIRE)
  → Generate 6-digit OTP
  → Redis: SET otp:{phone} "{otp}" EX 300
  → Twilio: send SMS to user

POST /otp/verify
  → Redis: GET otp:{phone}
  → Compare with submitted OTP
  → Match: DEL otp:{phone} → success (one-time use)
  → No match / expired: failure
```

## Redis Concepts Covered

| Command | Used For |
|---|---|
| `SET key value EX seconds` | Store OTP with auto-expiry |
| `GET key` | Fetch OTP for verification |
| `DEL key` | Delete after successful verify (one-time use) |
| `INCR key` | Atomic rate limit counter |
| `EXPIRE key seconds` | Set TTL on rate limit window |
| `TTL key` | Return remaining seconds to caller |

## Tech Stack

- Java 8
- Spring Boot 2.7.18
- Spring Data Redis + Lettuce
- Redis 7 (via Docker)
- Twilio SMS API

## Prerequisites

- Java 8 (Zulu)
- Maven
- Docker
- Twilio account ([twilio.com](https://www.twilio.com))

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

### 3. Configure credentials

Copy `application.properties.example` to `application.properties` and fill in your values:

```properties
# Redis
spring.redis.host=localhost
spring.redis.port=6379

# App
server.port=8080

# Twilio
twilio.account-sid=YOUR_ACCOUNT_SID
twilio.auth-token=YOUR_AUTH_TOKEN
twilio.phone-number=YOUR_TWILIO_PHONE_NUMBER
```

> **Never commit your real credentials.** `application.properties` is in `.gitignore`.

### 4. Run the application

```bash
./mvnw spring-boot:run
```

Or run `OtpApplication.java` directly from IntelliJ. Server starts on `http://localhost:8080`.

## API Endpoints

### Generate OTP (with SMS delivery)

```
POST /otp/generate?phoneNumber={phone}
```

Generates a 6-digit OTP, stores it in Redis with a 5-minute TTL, and sends it via SMS.

```bash
curl -X POST "http://localhost:8080/otp/generate?phoneNumber=%2B919999999999"
# OTP sent to +919999999999
```

### Generate OTP with Rate Limiting

```
POST /otp/generate?phoneNumber={phone}&rateLimit=true
```

Same as above but enforces max 3 requests per phone number per 10 minutes.

```bash
curl -X POST "http://localhost:8080/otp/generate?phoneNumber=%2B919999999999&rateLimit=true"
# 4th request → Too many requests. Try again in 583 seconds.
```

### Verify OTP

```
POST /otp/verify?phoneNumber={phone}&otp={otp}
```

Verifies against Redis. Deletes OTP on success — one-time use only.

```bash
curl -X POST "http://localhost:8080/otp/verify?phoneNumber=%2B919999999999&otp=482910"
# OTP verified successfully

# Same OTP again:
# Invalid or expired OTP
```

## Project Structure

```
src/main/java/com/demo/otp/
├── OtpApplication.java              # Spring Boot entry point
├── config/
│   └── RedisConfig.java             # RedisTemplate with String serializers
├── controller/
│   └── OtpController.java           # REST endpoints
└── service/
    ├── OtpService.java              # Redis operations + rate limiting
    └── TwilioSmsService.java        # Twilio SMS delivery
src/main/resources/
└── application.properties           # Config (not committed)
```

## Environment Setup for Twilio

1. Sign up at [twilio.com](https://www.twilio.com)
2. Get a phone number from the console
3. For trial accounts — verify recipient numbers under **Phone Numbers → Verified Caller IDs**
4. Copy Account SID, Auth Token, and phone number into `application.properties`

> Trial accounts can only send SMS to verified numbers. Upgrade to send to anyone.

## Inspecting Redis Directly

```bash
docker exec -it redis-otp redis-cli

KEYS otp:*                        # list all OTP keys
GET otp:+919999999999             # see stored OTP value
TTL otp:+919999999999             # seconds until expiry
KEYS otp:ratelimit:*              # list rate limit keys
TTL otp:ratelimit:+919999999999   # seconds until rate limit resets
```