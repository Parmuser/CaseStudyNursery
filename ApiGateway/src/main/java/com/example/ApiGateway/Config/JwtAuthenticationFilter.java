package com.example.ApiGateway.Config;



import reactor.core.publisher.Mono;

import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;

@Component
public class JwtAuthenticationFilter
        implements GlobalFilter {

    @Autowired
    private JwtUtil jwtUtil;

    @Override
    public Mono<Void> filter(
            ServerWebExchange exchange,
            GatewayFilterChain chain) {

    	String path = exchange.getRequest()
    	        .getPath().toString();

    	if (path.startsWith("/auth/")
    	        || path.equals("/auth")
    	        ||path.startsWith("/plants")
    	        ||path.equals("/plants")
    	        ||path.startsWith("/orders")
    	        ||path.equals("/orders")
    	        ||path.startsWith("/payments")
    	        ||path.equals("/payments")
    	        || path.startsWith("/swagger-ui/")
    	        || path.equals("/swagger-ui.html")
    	        || path.startsWith("/v3/api-docs")
    	        || path.startsWith("/webjars/")
    	        || path.endsWith("/v3/api-docs")) {

    	    return chain.filter(exchange);
    	}

        String authHeader =
                exchange.getRequest()
                        .getHeaders()
                        .getFirst(HttpHeaders.AUTHORIZATION);

        if(authHeader == null ||
                !authHeader.startsWith("Bearer ")) {

            exchange.getResponse()
                    .setStatusCode(HttpStatus.UNAUTHORIZED);

            return exchange.getResponse().setComplete();
        }

        String token =
                authHeader.substring(7);

        if(!jwtUtil.validateToken(token)) {

            exchange.getResponse()
                    .setStatusCode(HttpStatus.UNAUTHORIZED);

            return exchange.getResponse().setComplete();
        }

        return chain.filter(exchange);
    }
}
