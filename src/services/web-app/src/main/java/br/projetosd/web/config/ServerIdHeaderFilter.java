package br.projetosd.web.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

// Adiciona o header X-Server-Id em toda resposta HTTP (RF07)
@Component
public class ServerIdHeaderFilter extends OncePerRequestFilter {

    public static final String SERVER_ID_HEADER = "X-Server-Id";

    private final WebProperties webProperties;

    public ServerIdHeaderFilter(WebProperties webProperties) {
        this.webProperties = webProperties;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        response.setHeader(SERVER_ID_HEADER, webProperties.getServerId());
        filterChain.doFilter(request, response);
    }
}
