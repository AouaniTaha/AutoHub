package tn.esprit.autoloc.gateway.web;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Renders the fallback response for the PAYMENT route when the downstream call
 * fails or answers 5xx (including the load balancer's "no instance" 503).
 *
 * The stock CircuitBreaker filter's fallbackUri cannot dispatch in this Gateway
 * version, so the breaker still records and opens (visible on
 * /actuator/circuitbreakers) while this filter produces the user-visible body.
 *
 * Runs after ReactiveLoadBalancerClientFilter (10150) so it sees the final status.
 */
@Component
public class PaymentFallbackFilter implements GlobalFilter, Ordered {

    private static final String PREFIX = "/payment/";

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getURI().getPath();
        if (!path.startsWith(PREFIX)) {
            return chain.filter(exchange);
        }
        return chain.filter(exchange)
                .onErrorResume(error -> writeFallback(exchange))
                .then(Mono.defer(() -> {
                    ServerHttpResponse response = exchange.getResponse();
                    if (response.isCommitted()) {
                        return Mono.empty();
                    }
                    HttpStatus status = response.getStatusCode() == null
                            ? HttpStatus.OK
                            : HttpStatus.resolve(response.getStatusCode().value());
                    if (status != null && status.value() >= 500) {
                        return writeFallback(exchange);
                    }
                    return Mono.empty();
                }));
    }

    private Mono<Void> writeFallback(ServerWebExchange exchange) {
        ServerHttpResponse response = exchange.getResponse();
        if (response.isCommitted()) {
            return Mono.empty();
        }
        response.setStatusCode(HttpStatus.OK);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        response.getHeaders().set("X-Fallback", "PAYMENT");

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", "DOWN");
        body.put("service", "PAYMENT");
        body.put("message", "Service temporairement indisponible, reessayez plus tard");

        String json = "{"
                + "\"status\":\"" + body.get("status") + "\","
                + "\"service\":\"" + body.get("service") + "\","
                + "\"message\":\"" + body.get("message") + "\""
                + "}";
        DataBuffer buffer = response.bufferFactory().wrap(json.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(buffer));
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 1;
    }
}
