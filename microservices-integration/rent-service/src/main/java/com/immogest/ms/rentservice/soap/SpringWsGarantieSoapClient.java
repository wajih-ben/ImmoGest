package com.immogest.ms.rentservice.soap;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import java.io.StringReader;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.function.Supplier;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.stream.StreamResult;
import javax.xml.transform.stream.StreamSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.ws.client.core.WebServiceTemplate;
import org.w3c.dom.Document;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;
import java.io.StringWriter;

/**
 * Client SOAP vers garantie-soap-service protege par Resilience4j (Circuit Breaker + Retry, RM-03).
 */
@Component
public class SpringWsGarantieSoapClient implements GarantieSoapClient {

    private static final Logger LOG = LoggerFactory.getLogger(SpringWsGarantieSoapClient.class);
    private static final String NAMESPACE = "http://immogest.com/garantie/soap";

    private final WebServiceTemplate webServiceTemplate;
    private final String soapUrl;
    private final CircuitBreaker circuitBreaker;
    private final Retry retry;

    @Autowired
    public SpringWsGarantieSoapClient(
        @Value("${garantie.soap.url:http://localhost:8085/ws}") String soapUrl
    ) {
        this(new WebServiceTemplate(), soapUrl);
    }

    SpringWsGarantieSoapClient(WebServiceTemplate webServiceTemplate, String soapUrl) {
        this.webServiceTemplate = webServiceTemplate;
        this.soapUrl = soapUrl;
        this.circuitBreaker = CircuitBreaker.of(
            "garantieSoap",
            CircuitBreakerConfig.custom()
                .slidingWindowSize(5)
                .failureRateThreshold(50)
                .waitDurationInOpenState(Duration.ofSeconds(15))
                .build()
        );
        this.retry = Retry.of(
            "garantieSoap",
            RetryConfig.custom()
                .maxAttempts(2)
                .waitDuration(Duration.ofMillis(200))
                .build()
        );
    }

    @Override
    public GarantieDecision declareImpaye(Long bailId, Long appelLoyerId, BigDecimal montantDu) {
        Supplier<GarantieDecision> call = () -> invokeSoap(bailId, appelLoyerId, montantDu);
        Supplier<GarantieDecision> decorated = CircuitBreaker.decorateSupplier(
            circuitBreaker,
            Retry.decorateSupplier(retry, call)
        );
        try {
            return decorated.get();
        } catch (Exception ex) {
            LOG.warn("Service SOAP garantie indisponible pour bail {} / appel {} : {}", bailId, appelLoyerId, ex.getMessage());
            return fallbackDeclareImpaye(ex);
        }
    }

    protected GarantieDecision invokeSoap(Long bailId, Long appelLoyerId, BigDecimal montantDu) {
        String requestXml = """
            <tns:DeclareImpayeRequest xmlns:tns="%s">
                <tns:bailId>%d</tns:bailId>
                <tns:appelLoyerId>%d</tns:appelLoyerId>
                <tns:montantDu>%s</tns:montantDu>
            </tns:DeclareImpayeRequest>
            """.formatted(NAMESPACE, bailId, appelLoyerId, montantDu.toPlainString());

        StringWriter writer = new StringWriter();
        webServiceTemplate.sendSourceAndReceiveToResult(
            soapUrl,
            new StreamSource(new StringReader(requestXml)),
            new StreamResult(writer)
        );
        return parseResponse(writer.toString());
    }

    private GarantieDecision parseResponse(String xml) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            Document doc = factory.newDocumentBuilder().parse(new InputSource(new StringReader(xml)));

            String statut = readTag(doc, "statutGarantie");
            BigDecimal couvert = new BigDecimal(readTag(doc, "montantCouvert"));
            BigDecimal plafond = new BigDecimal(readTag(doc, "plafondAnnuelRestant"));
            String motif = readTag(doc, "motif");
            return new GarantieDecision(statut, couvert, plafond, true, motif);
        } catch (Exception ex) {
            throw new IllegalStateException("Reponse SOAP invalide: " + ex.getMessage(), ex);
        }
    }

    private String readTag(Document doc, String tag) {
        NodeList nodes = doc.getElementsByTagNameNS(NAMESPACE, tag);
        if (nodes.getLength() == 0) {
            nodes = doc.getElementsByTagName(tag);
        }
        return nodes.item(0).getTextContent().trim();
    }

    private GarantieDecision fallbackDeclareImpaye(Throwable ex) {
        return new GarantieDecision(
            "EN_ATTENTE_GARANTIE",
            BigDecimal.ZERO,
            null,
            false,
            "Service SOAP indisponible (" + ex.getMessage() + ")"
        );
    }
}
