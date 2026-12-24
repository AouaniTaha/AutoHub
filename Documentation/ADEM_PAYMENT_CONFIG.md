# Adem's Payment Service Configuration

## Your Machine Info
- **Machine:** adem
- **Tailscale IP:** 100.120.56.55
- **Eureka Server IP:** 100.114.157.76 (gasmi's machine)

## Required Changes to Payment Service

### 1. Update `Backend/Payment/src/main/resources/application.properties`

```properties
spring.application.name=payment
server.port=8087

# EUREKA CLIENT
eureka.client.service-url.defaultZone=http://100.114.157.76:8761/eureka
eureka.client.register-with-eureka=true
eureka.client.fetch-registry=true
eureka.instance.prefer-ip-address=true
eureka.instance.ip-address=100.120.56.55
eureka.instance.instance-id=${spring.application.name}:100.120.56.55:${server.port}

# Ignore virtual interfaces but ALLOW Tailscale for multi-machine deployment
spring.cloud.inetutils.ignored-interfaces[0]=vEthernet.*
spring.cloud.inetutils.ignored-interfaces[1]=VMware.*
spring.cloud.inetutils.ignored-interfaces[2]=VirtualBox.*
spring.cloud.inetutils.ignored-interfaces[3]=docker.*
spring.cloud.inetutils.ignored-interfaces[4]=br-.*

# ACTUATOR
management.endpoints.web.exposure.include=health,info
management.endpoint.health.show-details=always
```

### 2. Verify Dependencies in `pom.xml`

Ensure your Payment service has:
```xml
<dependency>
    <groupId>org.springframework.cloud</groupId>
    <artifactId>spring-cloud-starter-netflix-eureka-client</artifactId>
</dependency>
```

### 3. Verify Main Class Has Annotation

```java
@SpringBootApplication
@EnableDiscoveryClient
public class PaymentApplication {
    public static void main(String[] args) {
        SpringApplication.run(PaymentApplication.class, args);
    }
}
```

## Environment Variables (Optional)

If you prefer using environment variables instead of hardcoded values:

**IntelliJ Run Configuration → Environment Variables:**
```
EUREKA_HOST=100.114.157.76
MY_IP=100.120.56.55
```

Then in `application.properties`:
```properties
eureka.client.service-url.defaultZone=http://${EUREKA_HOST:100.114.157.76}:8761/eureka
eureka.instance.ip-address=${MY_IP:100.120.56.55}
eureka.instance.instance-id=${spring.application.name}:${MY_IP:100.120.56.55}:${server.port}
```

## Testing Your Service

1. **Start Eureka Server** on gasmi's machine (100.114.157.76:8761)
2. **Start Payment Service** on your machine
3. **Check Eureka Dashboard:** http://100.114.157.76:8761
   - You should see "PAYMENT" registered with IP 100.120.56.55:8087
4. **Test directly:** http://100.120.56.55:8087/actuator/health
5. **Test through Gateway:** http://100.114.157.76:8090/api/payments/actuator/health

## Important Notes

- **Remove any `Tailscale.*` from ignored-interfaces** - this was blocking Tailscale IPs
- **Your service name must be `payment`** (lowercase) to match Gateway routes
- **Gateway is on gasmi's machine** at 100.114.157.76:8090
- **All services register with Eureka** on gasmi's machine at 100.114.157.76:8761

## Network Diagram

```
Adem's Machine (100.120.56.55)
├── Payment Service (8087)
└── Tailscale VPN

Gasmi's Machine (100.114.157.76)
├── Eureka Server (8761)
├── Gateway (8090)
├── User Service (8081)
├── Vehicle Service (8082)
└── Tailscale VPN

Communication via Tailscale VPN
```

## Troubleshooting

**If Payment doesn't register in Eureka:**
- Check Tailscale is running: `tailscale status`
- Verify Eureka is accessible: `curl http://100.114.157.76:8761`
- Check Payment logs for connection errors

**If Gateway can't reach Payment:**
- Verify Payment registered with correct IP in Eureka dashboard
- Check Tailscale firewall allows port 8087
- Test direct access: `curl http://100.120.56.55:8087/actuator/health`
