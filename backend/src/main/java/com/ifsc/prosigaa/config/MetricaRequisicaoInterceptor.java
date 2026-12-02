package com.ifsc.prosigaa.config;

import com.ifsc.prosigaa.service.MetricaRequisicaoService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class MetricaRequisicaoInterceptor implements HandlerInterceptor {
    private final MetricaRequisicaoService metricaRequisicaoService;

    public MetricaRequisicaoInterceptor(MetricaRequisicaoService metricaRequisicaoService) {
        this.metricaRequisicaoService = metricaRequisicaoService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        request.setAttribute("inicio", System.currentTimeMillis());
        return true; // true = deixa passar; false = bloqueia
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        long inicio = (long) request.getAttribute("inicio");
        long tempoGastoMs = System.currentTimeMillis() - inicio;

        String metodo = request.getMethod();       // Ex: GET, POST
        String uri = request.getRequestURI();      // Ex: /postagem
        String endpoint = metodo + " " + uri; // Ex: "GET /postagem"
        int status = response.getStatus();         // Ex: 200, 400, 404

        // Aqui você chama seu service para salvar no banco ou validar algo
        metricaRequisicaoService.cadastrar(endpoint, tempoGastoMs, status, java.time.LocalDateTime.now());
    }

//    @Component
//    public class MeuInterceptor implements HandlerInterceptor {
//
//        private final SeuService seuService;
//
//        public MeuInterceptor(SeuService seuService) {
//            this.seuService = seuService;
//        }
//
//        // 1. RODA ANTES DO CONTROLLER (Validação, Segurança, Rate Limit, Headers)
//        @Override
//        public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
//            // A) Marcar tempo inicial para calcular latência
//            request.setAttribute("inicio", System.currentTimeMillis());
//
//            // B) Ler dados da requisição que o professor pode pedir:
//            String metodo = request.getMethod();               // GET, POST, PUT, DELETE
//            String uri = request.getRequestURI();              // Ex: /postagem/1
//            String queryString = request.getQueryString();     // Ex: faseId=1&materiaId=2 (pode ser null!)
//            String ipCliente = request.getRemoteAddr();        // IP de quem chamou (útil para Rate Limit)
//            String userAgent = request.getHeader("User-Agent");// Navegador / Postman / Curl
//            String authHeader = request.getHeader("Authorization"); // Token ou chave de API
//
//            // C) Exemplo de BLOQUEIO (ex: Rate Limit ou Header obrigatório ausente):
//            // if (authHeader == null) {
//            //     response.setStatus(401); // ou 429 (Too Many Requests), 403 (Forbidden)
//            //     response.setContentType("application/json;charset=UTF-8");
//            //     response.getWriter().write("{\"erro\": \"Acesso bloqueado pelo interceptor\"}");
//            //     return false; // <-- BARRA a requisição! Não chega no Controller.
//            // }
//
//            return true; // Deixa a requisição seguir para o Controller
//        }
//
//        // 2. RODA LOGO APÓS O CONTROLLER (Antes de enviar a resposta, se não deu erro)
//        @Override
//        public void postHandle(HttpServletRequest request, HttpServletResponse response, Object handler, ModelAndView modelAndView) {
//            // Útil para adicionar Headers customizados na resposta HTTP (ex: versão da API ou tempo)
//            response.addHeader("X-API-Version", "1.0");
//        }
//
//        // 3. RODA NO FINAL DE TUDO (Mesmo se o Controller lançou exceção 400, 404 ou 500)
//        @Override
//        public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
//            // Proteção contra NullPointerException caso o preHandle não tenha rodado
//            Object inicioAttr = request.getAttribute("inicio");
//            long tempoGastoMs = (inicioAttr != null) ? (System.currentTimeMillis() - (Long) inicioAttr) : 0L;
//
//            String metodo = request.getMethod();
//            String uri = request.getRequestURI();
//            int status = response.getStatus(); // Código HTTP real: 200, 201, 400, 404, 500
//            boolean teveErro = (ex != null || status >= 400);
//
//            // Salva no banco (garanta que esse método não lance exceção para não quebrar a resposta)
//            seuService.registrar(metodo, uri, status, tempoGastoMs);
//        }
//    }
    // http://localhost:8080/api/metricas

}
