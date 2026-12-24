# paradaux-api

Backend for `api.paradaux.io`: visit counters, the contact form and GeoIP lookups.
Spring Boot 4 on Java 25, PostgreSQL (MyBatis, Flyway) and Redis (rate limiting).

## Endpoints

| Method | Path | Notes |
| --- | --- | --- |
| GET | `/api/analytics/visits/projects` | Visit counts for every project |
| GET | `/api/analytics/visits/project/{project}` | Visit count for one project |
| POST | `/api/analytics/visits/visit` | Record a visit. Requires `X-SECRET` |
| POST | `/api/contact` | Contact form. Requires a Cloudflare Turnstile token |
| GET | `/api/geoip/lookup/{ip}` | Location and ASN for an IPv4/IPv6 address |
| GET | `/api/geoip/lookup/{address}/{prefixLength}` | City and ASN blocks overlapping a CIDR range |
| POST | `/api/geoip/sync` | Start a MaxMind import now. Requires `X-SECRET` |

Unauthenticated callers are limited to 75 requests per minute per address.

The full contract is the OpenAPI description at `/v3/api-docs`, browsable at
`/swagger-ui.html`.

Actuator (`/actuator/health`, `/actuator/health/{liveness,readiness}`, `/actuator/prometheus`)
is served on a separate management port, 8081 by default, which is not routed publicly.
Readiness includes the database; liveness does not.

## Build and test

Needs a JDK 25. No Docker or local database is required: the integration tests start
their own PostgreSQL.

```sh
./gradlew build      # compile, test, package
./gradlew test       # tests only
```

## Run locally

The `local` profile expects PostgreSQL on `localhost:5432` (user `postgres`, password
`example`) and Redis on `localhost:6379`. Flyway creates the schema on startup.

```sh
export CLOUDFLARE_TURNSTILE_SECRET=... DISCORD_WEBHOOK=... MAXMIND_USER_ID=... MAXMIND_LICENSE_KEY=...
./gradlew bootRun --args='--spring.profiles.active=local'
```

## Configuration

The `dev` and `prod` profiles read everything from the environment:

| Variable | Purpose |
| --- | --- |
| `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD` | PostgreSQL |
| `REDIS_PASSWORD` | Redis (host `redis`, port 6379) |
| `API_SECRET` | Value expected in the `X-SECRET` header |
| `CLOUDFLARE_TURNSTILE_SECRET` | Contact form verification |
| `DISCORD_WEBHOOK` | Contact form and GeoIP sync notifications |
| `MAXMIND_USER_ID`, `MAXMIND_LICENSE_KEY` | GeoLite2 CSV downloads |
| `MANAGEMENT_PORT` | Actuator port (default 8081) |

## GeoIP lookups

Every lookup reports a `scope`. Only `PUBLIC` addresses have data; private (RFC 1918,
IPv6 unique local), carrier-grade NAT, loopback, link-local, multicast and reserved
addresses are answered with their scope and no location or ASN.

```json
{
  "ip": "89.101.0.1",
  "scope": "PUBLIC",
  "network": "89.101.0.0/21",
  "location": {
    "continent": { "code": "EU", "name": "Europe" },
    "country": { "code": "IE", "name": "Ireland" },
    "inEuropeanUnion": true,
    "subdivisions": [{ "code": "L", "name": "Leinster" }],
    "city": "Dublin",
    "postalCode": "D02",
    "timeZone": "Europe/Dublin",
    "latitude": 53.3397,
    "longitude": -6.2492,
    "accuracyRadiusKm": 100
  },
  "asn": { "network": "89.100.0.0/15", "number": 6830, "organization": "Liberty Global Europe Holding B.V." },
  "attribution": "..."
}
```

`network`, `location`, `asn` and any field inside them are `null` when unknown.

A CIDR lookup (`/api/geoip/lookup/8.8.8.0/24`) returns `cityBlocks` and `asnBlocks`:
every block overlapping the range, ordered by network, at most 100 of each, with
`truncated: true` when there are more. Host bits are ignored. The range can be at
most a /16 (IPv4) or a /32 (IPv6).

## GeoIP data

GeoLite2 City and ASN CSVs are imported every Wednesday at 03:00, or on demand through
`POST /api/geoip/sync`. An import is a single transaction: lookups keep using the
previous data until it commits, and a failed import leaves that data untouched.

## Deployment

Pull requests run the tests. A push to `main` runs them again, then builds and pushes
the image to Harbor (`production-sha-*` and `prod` tags), which Argo CD rolls out to
production. Dependabot opens weekly update PRs against `main`.
