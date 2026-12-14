# Chennai Ride App — OOPs Engine & Spring Boot MongoDB Integration

A core Java 17 ride-hailing business engine for Chennai (Bike, Auto, Cab Economy, Cab Premium) integrated with a Spring Boot + MongoDB Atlas persistence and REST API layer.

---

## 1. How to Compile and Run

### Option A: Pure Java 17 Core Engine (Zero External Dependencies)

The `com.ridehailing.*` packages depend only on the Java 17 JDK.

**Windows:**
```bat
build.bat
```

**Linux / macOS:**
```bash
chmod +x build.sh
./build.sh
```

**Manual `javac --release 17`:**
```bash
mkdir -p out
find src/main/java/com/ridehailing -name "*.java" > sources.txt
javac --release 17 -encoding UTF-8 -d out @sources.txt
java -cp out com.ridehailing.check.SelfCheck
java -cp out com.ridehailing.app.ChennaiRideApp
```

### Option B: Spring Boot + MongoDB Atlas

MongoDB Atlas is configured in [application.properties](src/main/resources/application.properties) (`spring.mongodb.uri` and `spring.mongodb.database=chennai_ride_app`).

```bash
.\mvnw.cmd test
.\mvnw.cmd spring-boot:run
```

**REST Endpoints:**
- `GET /api/health` — Application & database status
- `POST /api/simulation/run` — Runs the simulated day and persists `customers`, `captains`, `rides`, and `simulation_runs` to MongoDB
- `GET /api/customers` — List persisted customers
- `GET /api/captains` — List persisted captains
- `GET /api/rides` — List persisted rides
- `GET /api/estimates?pickup=EGMORE&drop=TAMBARAM` — Live fare estimates across all 4 vehicle types

---

## 2. OOPs Concepts Map

| OOPs Concept | Implementation Location (Class + Method/Field) |
|---|---|
| **Encapsulation** | Private fields across all domain classes; `Ride` exposes no `setStatus()` — transitions occur only via `assignCaptain()`, `markArrived()`, `start()`, `changeDestination()`, `endEarly()`, `reachDestination()`, `markPaymentPending()`, `complete()`, and `cancel()`. |
| **Abstraction (abstract class)** | `User`, `Vehicle`, `Cab` are `abstract` classes with abstract contract methods (`User.getRole()`, `Vehicle.baseFare()`, `Cab.luggageCapacity()`). |
| **Abstraction (interface)** | `Payable` (`pay()`, `method()`, `status()`, `resultMessage()`) and `Notifier` (`notify()`, default `handles()`). |
| **Hierarchical inheritance** | `User -> Customer / Captain`; `Vehicle -> Bike / Auto / Cab`. |
| **Multilevel inheritance** | `Vehicle -> Cab -> CabEconomy / CabPremium` (`Cab` implements shared cab speeds and AC; `CabPremium` overrides `averageSpeedKmph()`). |
| **Runtime polymorphism** | `Vehicle.calculateBaseFare(double, long)` is `final` and invokes overridden `baseFare()`, `perKmRate()`, `perMinuteRate()`, `minimumFare()`. |
| **Dynamic dispatch** | `PaymentService.processPayment(Ride, Payable)` invokes `payable.pay(amount)` without any `instanceof` checks; `RideService` iterates `List<Notifier>` calling `handles()` and `notify()` polymorphically (including `WhatsAppNotifier` added with zero changes to `RideService`). |
| **Method overloading** | `Captain` has 3 constructors chained via `this(...)`; `Vehicle` has 2 constructors chained via `this(...)`; `Money.of(...)` has 3 factory overloads; `RideService.bookRide(...)` has 3 overloads. |
| **Composition** | `Captain` has a `private final Vehicle vehicle` (required, non-null, lifecycle tied to captain). |
| **Aggregation** | `Ride` references `Customer` (via `RideRequest`) and `Captain` independently. |
| **Immutability / Value Objects** | `Money` (`BigDecimal`, scale 2, `HALF_UP`, non-negative), `Location` (coordinate equality), `FareReceipt`, `FareEstimate`, `RideRequest`, `OutstandingFee`, `TimelineEntry`. |
| **Enums with fields & methods** | `VehicleType` (`canCarry()`), `RideStatus` (`isActive()`, `canBeCancelled()`), `CaptainStatus` (`canReceiveOffers()`), `PaymentMethod`, `PaymentStatus`, `CancellationReason` (nested `Party` enum). |
| **`static` members** | `Customer.ID_COUNTER`, `Captain.ID_COUNTER`, `Ride.ID_COUNTER`, `FareReceipt.GST_PERCENT`, `EarningsService.COMMISSION_PERCENT`, `Money.ZERO`, `ChennaiPlaces` constants. |
| **`final` keyword** | `final` classes (`Money`, `Location`, `Bike`, `Auto`, `CabEconomy`, `CabPremium`, `FareReceipt`), `final` methods (`Vehicle.calculateBaseFare()`, `User.equals()`, `User.hashCode()`, `User.moveTo()`), `final` fields. |
| **`equals()` / `hashCode()` / `toString()`** | Entity equality by `id` in `User`, `Ride`, and `registrationNumber` in `Vehicle`; value equality in `Money` and `Location` (coordinates only); `Cab.toString()` reuses `super.toString()`. |
| **Custom exceptions** | Checked `RideHailingException` hierarchy: `InvalidBookingException`, `OutOfServiceAreaException`, `ActiveRideExistsException`, `PaymentPendingException`, `NoCaptainAvailableException`, `CaptainNotEligibleException`, `CaptainBusyException`, `InvalidRideStatusException`, `InvalidOtpException`, `InsufficientWalletBalanceException`. |

---

## 3. Checked vs Unchecked Exceptions Design Decision

- **Checked (`RideHailingException` and its 10 subclasses):** Used for recoverable **business outcomes** that callers and UI/API layers must explicitly handle and translate into user-facing messages (e.g., `NoCaptainAvailableException`, `InvalidOtpException` with `attemptsLeft`, `InsufficientWalletBalanceException` with `balance` and `required`, `PaymentPendingException`, `OutOfServiceAreaException`). In `ChennaiRideApp`, every `RideHailingException` is caught and printed cleanly without crashing.
- **Unchecked (`IllegalArgumentException`, `IllegalStateException`, `UnsupportedOperationException`):** Used for **programming mistakes and invariant violations** that should never occur when callers honor contracts — such as negative `Money`, malformed Tamil Nadu vehicle plates, null arguments, peeking at another customer's OTP, attempting a second `pay()` on a single-use `Payable`, changing destination twice, or mutating `Customer.getRideHistory()`.

---

## 4. Class Diagram

```mermaid
classDiagram
    class User {
        <<abstract>>
        -String id
        -String name
        -String phone
        -Location location
        +getRole()* String
        +receiveRating(int) void
        +getAverageRating() double
    }
    class Customer {
        -String upiId
        -Money walletBalance
        -List~Ride~ rideHistory
        +topUpWallet(Money) void
        +debitWallet(Money) void
    }
    class Captain {
        -Vehicle vehicle
        -CaptainStatus status
        -Money duesOwed
        +verifyKyc() void
        +goOnline(Location, LocalDateTime) void
        +acceptRide(String, LocalDateTime) void
    }
    class Vehicle {
        <<abstract>>
        -String registrationNumber
        -String model
        -String colour
        +calculateBaseFare(double, long) Money
        +travelMinutes(double, boolean, boolean) long
    }
    class Cab {
        <<abstract>>
        +luggageCapacity()* int
        +hasAirConditioning() boolean
    }
    class Bike
    class Auto
    class CabEconomy
    class CabPremium
    class Payable {
        <<interface>>
        +pay(Money) PaymentStatus
    }
    class Notifier {
        <<interface>>
        +notify(User, RideEvent, String) void
        +handles(RideEvent) boolean
    }
    User <|-- Customer
    User <|-- Captain
    Captain *-- Vehicle : has-a
    Vehicle <|-- Bike
    Vehicle <|-- Auto
    Vehicle <|-- Cab
    Cab <|-- CabEconomy
    Cab <|-- CabPremium
    Payable <|.. CashPayment
    Payable <|.. UpiPayment
    Payable <|.. WalletPayment
    Notifier <|.. PushNotifier
    Notifier <|.. SmsNotifier
    Notifier <|.. WhatsAppNotifier
```
