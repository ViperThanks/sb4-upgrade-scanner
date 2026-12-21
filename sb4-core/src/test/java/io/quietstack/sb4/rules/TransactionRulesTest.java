package io.quietstack.sb4.rules;

import java.util.List;

import org.junit.jupiter.api.Test;

import io.quietstack.sb4.inventory.ProjectFacts;
import io.quietstack.sb4.model.Finding;
import io.quietstack.sb4.model.Severity;

import static io.quietstack.sb4.rules.RuleTestKit.MAIN_JAVA;
import static io.quietstack.sb4.rules.RuleTestKit.assertNone;
import static io.quietstack.sb4.rules.RuleTestKit.assertOnly;
import static io.quietstack.sb4.rules.RuleTestKit.file;
import static io.quietstack.sb4.rules.RuleTestKit.lines;
import static io.quietstack.sb4.rules.RuleTestKit.scan;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** SB4-036: 1-hop direct remote and synchronous messaging calls inside method- or class-level @Transactional methods. */
class TransactionRulesTest {

    private static final String REST_TEMPLATE_SERVICE = """
            package demo;
            import org.springframework.stereotype.Service;
            import org.springframework.transaction.annotation.Transactional;
            import org.springframework.web.client.RestTemplate;
            @Service
            public class OrderService {
                private final RestTemplate restTemplate = new RestTemplate();
                @Transactional
                public void reserve(Long id) {
                    restTemplate.postForObject("https://inventory.example.com/reserve", id, String.class);
                }
                public void outsideTransaction() {
                    restTemplate.getForObject("https://inventory.example.com/stock", String.class);
                }
            }
            """;

    @Test
    void methodLevelTransactionalWithRestTemplateCall_isP1() {
        List<Finding> findings = RuleTestKit.java("SB4-036", REST_TEMPLATE_SERVICE);
        assertOnly(findings, "SB4-036", 1);
        assertEquals(10, findings.get(0).line());
        assertEquals(Severity.P1, findings.get(0).severity());
        assertTrue(findings.get(0).message().contains("'reserve'"), findings.get(0).message());
        assertTrue(findings.get(0).message().contains("RestTemplate"), findings.get(0).message());
    }

    @Test
    void classLevelTransactionalCoversAllClientFamilies() {
        String source = """
                package demo;
                import org.springframework.transaction.annotation.Transactional;
                import org.springframework.web.client.RestClient;
                import org.springframework.web.reactive.function.client.WebClient;
                import okhttp3.OkHttpClient;
                import org.apache.http.impl.client.CloseableHttpClient;
                import org.springframework.kafka.core.KafkaTemplate;
                import org.springframework.amqp.rabbit.core.RabbitTemplate;
                @Transactional
                public class RemoteCalls {
                    private final RestClient restClient = RestClient.create();
                    private final WebClient webClient = WebClient.create();
                    private final java.net.http.HttpClient httpClient = java.net.http.HttpClient.newHttpClient();
                    private final OkHttpClient okHttpClient = new OkHttpClient();
                    private final CloseableHttpClient closeableHttpClient = null;
                    private final KafkaTemplate<String, String> kafkaTemplate = null;
                    private final RabbitTemplate rabbitTemplate = null;
                    public void rest() { restClient.get().uri("/x").retrieve().toBodilessEntity(); }
                    public void reactive() { webClient.get().uri("/x").retrieve().bodyToMono(String.class).block(); }
                    public void jdk() throws Exception { httpClient.send(null, null); }
                    public void ok() { okHttpClient.newCall(null).execute(); }
                    public void apache() throws Exception { closeableHttpClient.execute(null); }
                    public void kafka() { kafkaTemplate.send("topic", "payload").get(5, java.util.concurrent.TimeUnit.SECONDS); }
                    public void rabbit() { rabbitTemplate.convertSendAndReceive("exchange", "rk", "payload"); }
                    public void quiet() { restClient.get(); }
                }
                """;
        List<Finding> findings = RuleTestKit.java("SB4-036", source);
        // 7 个客户端各 1 条：rest/reactive/jdk/ok/apache/kafka/rabbit；quiet() 里的 restClient.get() 也算远程调用 → 共 8 条
        assertOnly(findings, "SB4-036", 8);
        assertEquals(List.of(18, 19, 20, 21, 22, 23, 24, 25), lines(findings));
        String messages = findings.stream().map(Finding::message).reduce("", (a, b) -> a + "\n" + b);
        for (String token : List.of("RestClient", "WebClient", "java.net.http.HttpClient", "OkHttpClient", "CloseableHttpClient",
                "KafkaTemplate synchronous send", "RabbitTemplate")) {
            assertTrue(messages.contains(token), token + " missing in " + messages);
        }
    }

    @Test
    void feignAndHttpExchangeInterfacesAreIndexedAndDetected() {
        String feign = """
                package demo;
                import org.springframework.cloud.openfeign.FeignClient;
                @FeignClient(name = "inventory")
                public interface InventoryClient {
                    int stock(String sku);
                }
                """;
        String httpExchange = """
                package demo;
                import org.springframework.web.service.annotation.HttpExchange;
                @HttpExchange("/shipping")
                public interface ShippingApi {
                    String quote(String id);
                }
                """;
        String service = """
                package demo;
                import org.springframework.stereotype.Service;
                import org.springframework.transaction.annotation.Transactional;
                @Service
                public class CheckoutService {
                    private final InventoryClient inventoryClient;
                    private final ShippingApi shippingApi;
                    public CheckoutService(InventoryClient inventoryClient, ShippingApi shippingApi) {
                        this.inventoryClient = inventoryClient;
                        this.shippingApi = shippingApi;
                    }
                    @Transactional
                    public void checkout() {
                        inventoryClient.stock("sku-1");
                        shippingApi.quote("id-1");
                    }
                }
                """;
        SourceFilePair pair = new SourceFilePair(service, feign, httpExchange);
        List<Finding> findings = scan("SB4-036", file(MAIN_JAVA, pair.service),
                file("src/main/java/demo/InventoryClient.java", pair.feign),
                file("src/main/java/demo/ShippingApi.java", pair.httpExchange));
        assertOnly(findings, "SB4-036", 2);
        assertEquals(List.of(14, 15), lines(findings));
        assertTrue(findings.get(0).message().contains("@InventoryClient"), findings.get(0).message());
        assertTrue(findings.get(1).message().contains("@ShippingApi"), findings.get(1).message());
        assertTrue(RuleTestKit.facts(file("src/main/java/demo/InventoryClient.java", pair.feign),
                file("src/main/java/demo/ShippingApi.java", pair.httpExchange)).remoteClientInterfaces()
                .containsAll(List.of("InventoryClient", "ShippingApi")));
    }

    private record SourceFilePair(String service, String feign, String httpExchange) {
    }

    @Test
    void httpExchangeOnInterfaceMethodsIndexesTheEnclosingInterface() {
        String api = """
                package demo;
                import org.springframework.web.service.annotation.HttpExchange;
                public interface BillingApi {
                    @HttpExchange(url = "/charge", method = "POST")
                    String charge(String id);
                }
                """;
        String service = """
                package demo;
                import org.springframework.transaction.annotation.Transactional;
                public class BillingService {
                    private BillingApi billingApi;
                    @Transactional
                    public void pay() {
                        billingApi.charge("1");
                    }
                }
                """;
        List<Finding> findings = scan("SB4-036", file(MAIN_JAVA, service), file("src/main/java/demo/BillingApi.java", api));
        assertOnly(findings, "SB4-036", 1);
        assertTrue(findings.get(0).message().contains("@BillingApi"), findings.get(0).message());
    }

    @Test
    void notSupportedAndNeverPropagationsAreExcludedIncludingMethodOverrideOfClassLevel() {
        String source = """
                package demo;
                import org.springframework.transaction.annotation.Propagation;
                import org.springframework.transaction.annotation.Transactional;
                public class MixedService {
                    private final RestTemplate restTemplate = new RestTemplate();
                    @Transactional(propagation = Propagation.NOT_SUPPORTED)
                    public void notSupported() {
                        restTemplate.getForObject("/x", String.class);
                    }
                    @Transactional(propagation = Propagation.NEVER)
                    public void never() {
                        restTemplate.getForObject("/x", String.class);
                    }
                    @Transactional(
                            propagation = Propagation.NOT_SUPPORTED
                    )
                    public void multiLineNotSupported() {
                        restTemplate.getForObject("/x", String.class);
                    }
                }
                """;
        assertNone(RuleTestKit.java("SB4-036", source), "NOT_SUPPORTED / NEVER never run in a transaction");

        String classLevel = """
                package demo;
                import org.springframework.transaction.annotation.Propagation;
                import org.springframework.transaction.annotation.Transactional;
                @Transactional
                public class MixedService {
                    private final RestTemplate restTemplate = new RestTemplate();
                    @Transactional(propagation = Propagation.NOT_SUPPORTED)
                    public void skipped() {
                        restTemplate.getForObject("/x", String.class);
                    }
                    public void active() {
                        restTemplate.getForObject("/x", String.class);
                    }
                }
                """;
        List<Finding> findings = RuleTestKit.java("SB4-036", classLevel);
        assertOnly(findings, "SB4-036", 1);
        assertEquals(12, findings.get(0).line());
        assertTrue(findings.get(0).message().contains("class-level @Transactional"), findings.get(0).message());
    }

    @Test
    void commentsStringsAndNonTransactionalCallsAreNotFlagged() {
        String source = """
                package demo;
                import org.springframework.transaction.annotation.Transactional;
                @Transactional
                public class QuietService {
                    private final RestTemplate restTemplate = new RestTemplate();
                    // restTemplate.getForObject("/commented", String.class);
                    public void safe() {
                        String text = "@Transactional restTemplate.getForObject(\\"/x\\", String.class)";
                        log.info("restTemplate.getForObject called {}", text);
                    }
                    public void databaseOnly() {
                        repository.save(entity);
                    }
                }
                """;
        assertNone(RuleTestKit.java("SB4-036", source));
    }

    @Test
    void abstractTransactionalMethodsAndUnusedClientsStaySilent() {
        String api = """
                package demo;
                import org.springframework.transaction.annotation.Transactional;
                public interface PaymentApi {
                    @Transactional
                    void pay();
                }
                """;
        String service = """
                package demo;
                import org.springframework.transaction.annotation.Transactional;
                public class PlainService {
                    private final RestTemplate restTemplate = new RestTemplate();
                    @Transactional
                    public void save() {
                        repository.save(entity);
                        webClient.get().uri("/x").retrieve().toBodilessEntity();
                    }
                }
                """;
        assertNone(scan("SB4-036", file("src/main/java/demo/PaymentApi.java", api)));
        assertNone(scan("SB4-036", file(MAIN_JAVA, service)), "webClient was never declared as a WebClient field");
    }

    @Test
    void unannotatedApiContractBeforeFeignClientDoesNotStealTheAnnotation() {
        // 回归 R2-S1：普通 API 契约接口在前、@FeignClient 客户端接口在后同文件时，注解必须归给 Client 而不是 API。
        String combined = """
                package demo;
                import org.springframework.cloud.openfeign.FeignClient;
                public interface InventoryApi {
                    int stock(String sku);
                }
                @FeignClient(name = "inventory")
                public interface InventoryClient extends InventoryApi {
                    @Override
                    int stock(String sku);
                }
                """;
        String service = """
                package demo;
                import org.springframework.transaction.annotation.Transactional;
                public class CheckoutService {
                    private final InventoryClient inventoryClient;
                    public CheckoutService(InventoryClient inventoryClient) { this.inventoryClient = inventoryClient; }
                    @Transactional
                    public void checkout() {
                        inventoryClient.stock("sku-1");
                    }
                }
                """;
        ProjectFacts facts = RuleTestKit.facts(
                file("src/main/java/demo/InventoryContracts.java", combined),
                file(MAIN_JAVA, service));
        assertEquals(java.util.Set.of("InventoryClient"), facts.remoteClientInterfaces(),
                "the class-level @FeignClient belongs to the interface declared right after it, not the earlier contract");
        List<Finding> findings = scan("SB4-036", file(MAIN_JAVA, service),
                file("src/main/java/demo/InventoryContracts.java", combined));
        assertOnly(findings, "SB4-036", 1);
        assertEquals(8, findings.get(0).line());
        assertTrue(findings.get(0).message().contains("@InventoryClient"), findings.get(0).message());
    }

    @Test
    void twoFeignClientsInTheSameFileAreBothIndexed() {
        // 回归 R2-S1：同文件两个 @FeignClient 接口都要索引（第一个接口体结束后，第二个注解归第二个接口）。
        String combined = """
                package demo;
                import org.springframework.cloud.openfeign.FeignClient;
                @FeignClient(name = "a")
                public interface ClientA {
                    String a();
                }
                @FeignClient(name = "b")
                public interface ClientB {
                    String b();
                }
                """;
        String service = """
                package demo;
                import org.springframework.transaction.annotation.Transactional;
                public class MultiClientService {
                    private final ClientA clientA;
                    private final ClientB clientB;
                    public MultiClientService(ClientA clientA, ClientB clientB) {
                        this.clientA = clientA;
                        this.clientB = clientB;
                    }
                    @Transactional
                    public void callBoth() {
                        clientA.a();
                        clientB.b();
                    }
                }
                """;
        ProjectFacts facts = RuleTestKit.facts(file("src/main/java/demo/Clients.java", combined));
        assertEquals(java.util.Set.of("ClientA", "ClientB"), facts.remoteClientInterfaces());
        List<Finding> findings = scan("SB4-036", file(MAIN_JAVA, service),
                file("src/main/java/demo/Clients.java", combined));
        assertOnly(findings, "SB4-036", 2);
        assertEquals(List.of(12, 13), lines(findings));
    }

    @Test
    void webClientWithoutBlockAndKafkaSendWithoutGetStaySilent() {
        // 回归 R2-S2：规格只把 WebClient(...block()) 与 KafkaTemplate.send(...).get(...) 当作事务内远程调用；
        // subscribe() 链与裸 send() 不阻塞事务，不能报（变异 036d/036e 必须变红）。
        String source = """
                package demo;
                import org.springframework.transaction.annotation.Transactional;
                import org.springframework.web.reactive.function.client.WebClient;
                import org.springframework.kafka.core.KafkaTemplate;
                @Transactional
                public class FireAndForgetService {
                    private final WebClient webClient = WebClient.create();
                    private final KafkaTemplate<String, String> kafkaTemplate = null;
                    public void subscribeOnly() {
                        webClient.get().uri("/x").retrieve().bodyToMono(String.class).subscribe();
                    }
                    public void sendWithoutGet() {
                        kafkaTemplate.send("topic", "payload");
                    }
                    public void blockingCall() {
                        webClient.get().uri("/x").retrieve().bodyToMono(String.class).block();
                    }
                }
                """;
        List<Finding> findings = RuleTestKit.java("SB4-036", source);
        assertOnly(findings, "SB4-036", 1);
        assertEquals(16, findings.get(0).line(), "only the .block() call is a blocking remote call inside the transaction");
    }

}
