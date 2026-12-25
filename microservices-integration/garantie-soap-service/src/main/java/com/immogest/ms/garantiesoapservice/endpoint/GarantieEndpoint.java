package com.immogest.ms.garantiesoapservice.endpoint;

import java.math.BigDecimal;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.xml.parsers.DocumentBuilderFactory;
import org.springframework.ws.server.endpoint.annotation.Endpoint;
import org.springframework.ws.server.endpoint.annotation.PayloadRoot;
import org.springframework.ws.server.endpoint.annotation.RequestPayload;
import org.springframework.ws.server.endpoint.annotation.ResponsePayload;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * Simulateur SOAP Garantie Loyers (RM-03).
 */
@Endpoint
public class GarantieEndpoint {

    public static final String NAMESPACE_URI = "http://immogest.com/garantie/soap";
    private static final BigDecimal PLAFOND_ANNUEL_DEFAUT = new BigDecimal("60000.00");

    private final Map<Long, BigDecimal> plafondParBail = new ConcurrentHashMap<>();

    @PayloadRoot(namespace = NAMESPACE_URI, localPart = "DeclareImpayeRequest")
    @ResponsePayload
    public Element declareImpaye(@RequestPayload Element request) throws Exception {
        long bailId = Long.parseLong(readTag(request, "bailId"));
        BigDecimal montantDu = new BigDecimal(readTag(request, "montantDu"));

        BigDecimal restant = plafondParBail.getOrDefault(bailId, PLAFOND_ANNUEL_DEFAUT);
        String statut;
        BigDecimal couvert;
        String motif;

        if (bailId <= 0 || montantDu.compareTo(BigDecimal.ZERO) <= 0 || restant.compareTo(montantDu) < 0) {
            statut = "REFUSE";
            couvert = BigDecimal.ZERO;
            motif = "Plafond annuel insuffisant ou demande invalide";
        } else {
            statut = "COUVERT";
            couvert = montantDu;
            restant = restant.subtract(montantDu);
            plafondParBail.put(bailId, restant);
            motif = "Sinistre pris en charge par la garantie loyers";
        }

        return buildResponse(statut, couvert, restant, motif);
    }

    private String readTag(Element parent, String tag) {
        NodeList nodes = parent.getElementsByTagNameNS(NAMESPACE_URI, tag);
        if (nodes.getLength() == 0) {
            nodes = parent.getElementsByTagName(tag);
        }
        return nodes.item(0).getTextContent().trim();
    }

    private Element buildResponse(String statut, BigDecimal couvert, BigDecimal restant, String motif) throws Exception {
        Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().newDocument();
        Element root = doc.createElementNS(NAMESPACE_URI, "DeclareImpayeResponse");
        doc.appendChild(root);

        appendText(doc, root, "statutGarantie", statut);
        appendText(doc, root, "montantCouvert", couvert.toPlainString());
        appendText(doc, root, "plafondAnnuelRestant", restant.toPlainString());
        appendText(doc, root, "motif", motif);
        return root;
    }

    private void appendText(Document doc, Element parent, String name, String value) {
        Element el = doc.createElementNS(NAMESPACE_URI, name);
        el.setTextContent(value);
        parent.appendChild(el);
    }
}
