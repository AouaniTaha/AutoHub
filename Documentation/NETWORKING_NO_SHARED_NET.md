# Networking in Distributed Deployment - No Shared Docker Network

## 🎯 Key Concept

**Important**: When deploying across multiple machines, there is NO shared Docker network. Each service is on a different machine and communicates via public IPs or domains.

---

## 🌐 How It Works Without Shared Network

### Traditional Docker Compose (Single Machine)
```
┌─────────────────────────────────────────┐
│   Single Machine - Docker Network       │
│   (bridge network: autohub-network)      │
├─────────────────────────────────────────┤
│                                         │
│  ┌──────────┐   ┌──────────┐            │
│  │ Service A│◄──┤Service B │            │
│  │:8081     │   │:8082     │            │
│  └──────────┘   └──────────┘            │
│       │             │                   │
│       └─────┬───────┘                   │
│             ▼                           │
│      Shared Docker Network              │
└─────────────────────────────────────────┘
```

### Distributed Deployment (Multiple Machines - NO Shared Network)
```
┌─────────────────┐   ┌─────────────────┐   ┌─────────────────┐
│  Machine 1      │   │  Machine 2      │   │  Machine 3      │
│  (Taha)          │   │  (Mohamed Ali)  │   │  (Emir)         │
├─────────────────┤   ├─────────────────┤   ├─────────────────┤
│                 │   │                 │   │                 │
│  ┌───────────┐  │   │  ┌───────────┐  │   │  ┌───────────┐  │
│  │User MS    │  │   │  │Vehicle MS │  │   │  │Listings MS│  │
│  │+User DB   │  │   │  │+H2 DB     │  │   │  │+List DB  │  │
│  │+Volume    │  │   │  │+Volume    │  │   │  │+Volume   │  │
│  └─────┬─────┘  │   │  └─────┬─────┘  │   │  └─────┬─────┘  │
│        │        │   │        │        │   │        │        │
│        │        │   │        │        │   │        │        │
│   Port 8081     │   │   Port 8082     │   │   Port 8083     │
│        │        │   │        │        │   │        │        │
│        ▼        │   │        ▼        │   │        ▼        │
│  Public IP 1    │   │  Public IP 2    │   │  Public IP 3    │
└─────────────────┘   └─────────────────┘   └─────────────────┘
        │                    │                    │
        └────────────────────┼────────────────────┘
                             ▼
                  ┌──────────────────────┐
                  │  Machine 7 (Your)    │
                  │  (Shared Infra)      │
                  ├──────────────────────┤
                  │  ┌──────────────┐   │
                  │  │Eureka (8761)  │   │
                  │  │Eureka (8762)  │   │
                  │  │Gateway (8090) │   │
                  │  │RabbitMQ      │   │
                  │  │Keycloak      │   │
                  │  └──────────────┘   │
                  │  Public IP 7        │
                  └──────────────────────┘
```

---

## 🔑 Key Differences

### With Shared Docker Network (Single Machine)
- Services communicate using container names: `http://user-db:5432`
- All on same `autohub-network`
- Internal IP addresses within Docker network
- No public access needed

### Without Shared Network (Distributed Machines)
- Services communicate using **public IPs**: `http://203.0.113.5:8081`
- Each on different machine
- Public IP or domain required
- Port forwarding needed (home network) or cloud hosting

---

## 📡 Communication Flow

### 1. Service Registration in Eureka

**On each team member's machine:**

```yaml
# application-distributed.properties
eureka.client.service-url.defaultZone=http://YOUR_PUBLIC_IP:8761/eureka,http://YOUR_PUBLIC_IP:8762/eureka
eureka.instance.prefer-ip-address=true
eureka.instance.ip-address=${MY_PUBLIC_IP}  # Your public IP
```

**Registration:**
```
User Service (Machine 1) → Eureka (Machine 7)
  "I am user, my IP is 203.0.113.5, port 8081"

Vehicle Service (Machine 2) → Eureka (Machine 7)
  "I am vehicles, my IP is 198.51.100.2, port 8082"

Listings Service (Machine 3) → Eureka (Machine 7)
  "I am listings, my IP is 192.0.2.1, port 8083"
```

### 2. Service Discovery via Eureka

**Order Service needs to call User Service:**

```java
@FeignClient(name = "user")
public interface UserClient {
    @GetMapping("/api/users/{id}")
    UserDto getUser(@PathVariable Long id);
}
```

**What happens:**
1. Order asks Eureka: "Where is 'user' service?"
2. Eureka responds: "user is at 203.0.113.5:8081"
3. Order calls: `http://203.0.113.5:8081/api/users/1`

### 3. Gateway Routing

**Client request to Gateway:**

```
Client → http://YOUR_PUBLIC_IP:8090/api/users
```

**Gateway:**
1. Looks up 'user' in Eureka
2. Gets: 203.0.113.5:8081
3. Forwards: `http://203.0.113.5:8081/api/users`

---

## 🌍 Getting Public IPs

### Option 1: Cloud Hosting (Recommended)

Deploy shared infrastructure (Eureka, Gateway, RabbitMQ, Keycloak) to cloud:

**AWS EC2 Example:**
1. Launch EC2 instance
2. Get public IP: `52.13.45.67`
3. Configure security group to allow ports: 8761, 8762, 8090, 5672, 15672, 8180
4. All team members use this IP in their `.env` files

**Free Cloud Options:**
- Oracle Cloud Free Tier (always free)
- AWS Free Tier (12 months)
- GCP Free Tier ($300 credit)
- Azure Free Tier (12 months)

### Option 2: Home Network with Port Forwarding

Each team member:

1. **Get public IP:**
   ```bash
   curl ifconfig.me
   # Output: 203.0.113.5
   ```

2. **Configure router port forwarding:**
   - Access router: http://192.168.1.1
   - Port forwarding → NAT
   - Forward 8081 to your machine's local IP (e.g., 192.168.1.10)
   - Forward 8082 to Mohamed Ali's machine
   - etc.

3. **Test from outside:**
   ```bash
   # From mobile data (different network)
   curl http://203.0.113.5:8081/actuator/health
   ```

### Option 3: Dynamic DNS (Home Network)

Use services like:
- **no-ip.com** (free)
- **duckdns.org** (free)
- **dyndns.org** (paid)

**Example with DuckDNS:**
1. Register: `yourname.duckdns.org`
2. Install DuckDNS client on your machine
3. DuckDNS updates when your public IP changes
4. Use domain instead of IP: `http://yourname.duckdns.org:8081`

---

## 🔧 Configuration Without Shared Network

### Update `.env` File

```bash
# .env file at project root

# Shared Infrastructure (Your machine with public IP)
EUREKA_URLS=http://YOUR_PUBLIC_IP:8761/eureka,http://YOUR_PUBLIC_IP:8762/eureka
RABBITMQ_HOST=YOUR_PUBLIC_IP
KEYCLOAK_ISSUER_URI=http://YOUR_PUBLIC_IP:8180/realms/autohub
```

### Each Service's Docker Compose

The docker-compose files don't need shared networks because:
- MS and DB are on same machine → use bridge network (local)
- Inter-service communication → use public IPs via Eureka

```yaml
# docker-compose.user.yml example
networks:
  autohub-network:        # Local bridge network (machine-local)
    driver: bridge

services:
  user-db:
    # On same machine as user MS
    networks:
      - autohub-network
  
  user:
    # Connects to user-db via local network
    # Communicates with other services via public IPs
    networks:
      - autohub-network
```

---

## 📋 Step-by-Step Setup

### 1. Your Machine (Shared Infrastructure)

```bash
# Get your public IP
curl ifconfig.me
# Let's say: 52.13.45.67

# Configure router port forwarding (if home network)
# Forward: 8761, 8762, 8090, 5672, 15672, 8180 to your machine

# OR use cloud with public IP

# Start shared infrastructure
docker-compose -f docker-compose.shared.yml up -d

# Verify accessible from outside
curl http://52.13.45.67:8761  # Eureka
curl http://52.13.45.67:8090  # Gateway
```

### 2. Share Your Public IP with Team

Update team documentation:
```
Shared Infrastructure:
- Eureka: http://52.13.45.67:8761 and :8762
- Gateway: http://52.13.45.67:8090
- RabbitMQ: 52.13.45.67:5672
- Keycloak: http://52.13.45.67:8180
```

### 3. Each Team Member Configures

```bash
# Each member edits .env file
EUREKA_URLS=http://52.13.45.67:8761/eureka,http://52.13.45.67:8762/eureka
RABBITMQ_HOST=52.13.45.67
KEYCLOAK_ISSUER_URI=http://52.13.45.67:8180/realms/autohub
```

### 4. Each Team Member Gets Their Public IP

```bash
# Taha
curl ifconfig.me  # Let's say: 203.0.113.5
# Port forward 8081

# Mohamed Ali
curl ifconfig.me  # Let's say: 198.51.100.2
# Port forward 8082

# Emir
curl ifconfig.me  # Let's say: 192.0.2.1
# Port forward 8083
```

### 5. Each Team Member Runs Their Service

```bash
# Taha
docker-compose -f docker-compose.user.yml up -d

# Mohamed Ali
docker-compose -f docker-compose.vehicle.yml up -d

# Emir
docker-compose -f docker-compose.listings.yml up -d
```

### 6. Verification

**Open Eureka Dashboard:**
```
http://52.13.45.67:8761
```

**Expected:**
```
Instances currently registered with Eureka

USER (1):
  203.0.113.5:user:8081

VEHICLES (1):
  198.51.100.2:vehicles:8082

LISTINGS (1):
  192.0.2.1:listings:8083
```

---

## 🎯 Why No Shared Network?

### Professor's Reasoning

1. **Docker Networks are local to one machine**
   - Bridge networks don't span across machines
   - Overlay networks require Docker Swarm/Kubernetes
   - Too complex for this project

2. **Public IPs are simpler**
   - Each service accessible via its public IP
   - No special networking setup
   - Works with any hosting (home, cloud)

3. **Real-world scenario**
   - Microservices often span different data centers
   - Services communicate over internet/intranet
   - Not all in one Docker network

---

## 🔐 Security Considerations

### For Production

1. **Use HTTPS**
   - Get SSL certificates (Let's Encrypt)
   - Configure HTTPS on all services
   - Or use cloud load balancer with SSL termination

2. **Firewall Rules**
   - Only expose necessary ports
   - Use security groups (cloud)
   - Restrict access to specific IPs if possible

3. **VPN Alternative**
   - If you don't want public IPs
   - Set up VPN (Tailscale, WireGuard)
   - Services communicate via VPN IPs
   - More secure but more complex

---

## 📊 Summary Table

| Aspect | Shared Network (Single Machine) | No Shared Network (Distributed) |
|--------|----------------------------------|----------------------------------|
| Network | Docker bridge network | Public internet |
| Communication | Container names | Public IPs/Domains |
| Deployment | Single `docker-compose up` | Individual per machine |
| Complexity | Low | Medium |
| Scalability | Limited to one machine | Unlimited |
| Real-world | Development | Production |

---

## ✅ Checklist for Your Team

### For You (Shared Infrastructure)
- [ ] Public IP or cloud instance
- [ ] Port forwarding configured (if home network)
- [ ] Eureka accessible from outside
- [ ] Gateway accessible from outside
- [ ] Share public IP with team

### For Each Team Member
- [ ] Public IP obtained
- [ ] Port forwarding configured for service port
- [ ] `.env` file updated with your public IP
- [ ] Service container running
- [ ] Database container running
- [ ] Service registered in Eureka with public IP
- [ ] Service accessible from outside

---

## 🆚 Troubleshooting

### Service Not Registering in Eureka

**Problem:** Service doesn't appear in Eureka

**Solution:**
```bash
# Check if Eureka is accessible from member's machine
curl http://YOUR_PUBLIC_IP:8761/eureka

# If not accessible:
# 1. Check your firewall allows port 8761
# 2. Check router port forwarding
# 3. Check if using cloud, security group allows port
```

### Services Can't Communicate

**Problem:** Service A can't call Service B

**Solution:**
```bash
# Check Service B is accessible via public IP
curl http://SERVICE_B_PUBLIC_IP:SERVICE_B_PORT/actuator/health

# If not accessible:
# 1. Check Service B's port forwarding
# 2. Check Service B's firewall
# 3. Verify Service B is running
```

### Public IP Changes

**Problem:** Home ISP changes public IP

**Solution:**
1. Use Dynamic DNS (no-ip.com, duckdns.org)
2. Update `.env` files with new IP
3. Restart services

---

## 📚 Related Documentation

- [QUICK_START_DISTRIBUTED.md](QUICK_START_DISTRIBUTED.md) - Quick setup guide
- [DISTRIBUTED_DEPLOYMENT.md](DISTRIBUTED_DEPLOYMENT.md) - Full deployment guide
- [CONTAINER_PATTERN.md](CONTAINER_PATTERN.md) - Container pattern details
