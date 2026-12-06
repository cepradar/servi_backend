package com.inventory.service;

import com.inventory.config.DianProperties;
import com.inventory.dto.CompanyDto;
import com.inventory.model.Cliente;
import com.inventory.model.Factura;
import com.inventory.service.FacturacionElectronicaService.FacturaContexto;
import com.inventory.service.FacturacionElectronicaService.FacturaItem;
import org.springframework.stereotype.Service;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import java.io.StringWriter;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

/** Construye el XML UBL 2.1 (Invoice) de la factura electrónica de venta. */
@Service
public class UblXmlService {

    static final String NS_INVOICE = "urn:oasis:names:specification:ubl:schema:xsd:Invoice-2";
    static final String NS_CAC = "urn:oasis:names:specification:ubl:schema:xsd:CommonAggregateComponents-2";
    static final String NS_CBC = "urn:oasis:names:specification:ubl:schema:xsd:CommonBasicComponents-2";
    static final String NS_EXT = "urn:oasis:names:specification:ubl:schema:xsd:CommonExtensionComponents-2";

    private final DianProperties dian;
    private final CompanyService companyService;

    public UblXmlService(DianProperties dian, CompanyService companyService) {
        this.dian = dian;
        this.companyService = companyService;
    }

    public Document construir(FacturaContexto ctx) throws Exception {
        Factura f = ctx.getFactura();
        Cliente cli = ctx.getCliente();
        Optional<CompanyDto> company = companyService.getCompanyInfo();

        DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
        dbf.setNamespaceAware(true);
        dbf.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        Document doc = dbf.newDocumentBuilder().newDocument();

        Element inv = doc.createElementNS(NS_INVOICE, "Invoice");
        inv.setAttributeNS(XMLConstants.XMLNS_ATTRIBUTE_NS_URI, "xmlns:cac", NS_CAC);
        inv.setAttributeNS(XMLConstants.XMLNS_ATTRIBUTE_NS_URI, "xmlns:cbc", NS_CBC);
        inv.setAttributeNS(XMLConstants.XMLNS_ATTRIBUTE_NS_URI, "xmlns:ext", NS_EXT);
        doc.appendChild(inv);

        Element ext = el(doc, inv, NS_EXT, "ext:UBLExtensions");
        Element extension = el(doc, ext, NS_EXT, "ext:UBLExtension");
        el(doc, extension, NS_EXT, "ext:ExtensionContent");

        cbc(doc, inv, "UBLVersionID", "UBL 2.1");
        cbc(doc, inv, "CustomizationID", "10");
        cbc(doc, inv, "ProfileID", "DIAN 2.1: Factura Electrónica de Venta");
        cbc(doc, inv, "ProfileExecutionID", dian.getAmbiente());
        cbc(doc, inv, "ID", f.getConsecutivoDian());
        Element uuid = cbc(doc, inv, "UUID", f.getCufe());
        uuid.setAttribute("schemeName", "CUFE-SHA384");
        cbc(doc, inv, "IssueDate", f.getFechaExpedicion().format(DateTimeFormatter.ISO_LOCAL_DATE));
        cbc(doc, inv, "IssueTime", f.getFechaExpedicion().format(DateTimeFormatter.ofPattern("HH:mm:ss")) + "-05:00");
        if (f.getFechaVencimiento() != null) {
            cbc(doc, inv, "DueDate", f.getFechaVencimiento().format(DateTimeFormatter.ISO_LOCAL_DATE));
        }
        cbc(doc, inv, "InvoiceTypeCode", "01");
        cbc(doc, inv, "Note", "Origen: " + f.getTipoOrigen() + " " + f.getOrigenId());
        cbc(doc, inv, "DocumentCurrencyCode", "COP");
        cbc(doc, inv, "LineCountNumeric", String.valueOf(ctx.getItems().size()));

        Element supplier = el(doc, el(doc, inv, NS_CAC, "cac:AccountingSupplierParty"), NS_CAC, "cac:Party");
        String emisorNombre = f.getEmisorRazonSocial() != null && !f.getEmisorRazonSocial().isBlank()
                ? f.getEmisorRazonSocial() : company.map(c -> nz(c.getRazonSocial())).orElse("");
        String emisorNit = f.getEmisorNit() != null && !f.getEmisorNit().isBlank()
                ? f.getEmisorNit() : company.map(c -> nz(c.getNit())).orElse("");
        String emisorResponsabilidad = f.getEmisorResponsabilidadFiscal() != null
                && !f.getEmisorResponsabilidadFiscal().isBlank()
                ? f.getEmisorResponsabilidadFiscal() : dian.getResponsabilidad();
        parte(doc, supplier, emisorNombre, emisorNit, emisorResponsabilidad);

        Element customer = el(doc, el(doc, inv, NS_CAC, "cac:AccountingCustomerParty"), NS_CAC, "cac:Party");
        String nombreCli = cli == null ? "Consumidor final"
                : (nz(cli.getNombre()) + " " + nz(cli.getApellido())).trim();
        parte(doc, customer, nombreCli, cli == null ? "222222222222" : nz(cli.getNit()), "R-99-PN");

        Element pm = el(doc, inv, NS_CAC, "cac:PaymentMeans");
        cbc(doc, pm, "ID", "CONTADO".equals(f.getFormaPago()) ? "1" : "2");
        cbc(doc, pm, "PaymentMeansCode", "10");
        if (f.getFechaVencimiento() != null) {
            cbc(doc, pm, "PaymentDueDate", f.getFechaVencimiento().format(DateTimeFormatter.ISO_LOCAL_DATE));
        }

        Element tax = el(doc, inv, NS_CAC, "cac:TaxTotal");
        monto(doc, tax, "TaxAmount", f.getIva());
        Element sub = el(doc, tax, NS_CAC, "cac:TaxSubtotal");
        monto(doc, sub, "TaxableAmount", f.getSubtotal());
        monto(doc, sub, "TaxAmount", f.getIva());
        Element cat = el(doc, sub, NS_CAC, "cac:TaxCategory");
        cbc(doc, cat, "Percent", f.getIva().signum() == 0 ? "0.00" : "19.00");
        cbc(doc, el(doc, cat, NS_CAC, "cac:TaxScheme"), "ID", "01");

        Element lmt = el(doc, inv, NS_CAC, "cac:LegalMonetaryTotal");
        monto(doc, lmt, "LineExtensionAmount", f.getSubtotal());
        monto(doc, lmt, "TaxExclusiveAmount", f.getSubtotal());
        monto(doc, lmt, "TaxInclusiveAmount", f.getTotal());
        monto(doc, lmt, "AllowanceTotalAmount", f.getDescuentos());
        monto(doc, lmt, "PayableAmount", f.getTotal());

        List<FacturaItem> items = ctx.getItems();
        for (int i = 0; i < items.size(); i++) {
            FacturaItem it = items.get(i);
            BigDecimal iva = FacturacionElectronicaService.ivaIncluido(it);
            BigDecimal base = it.getTotal().subtract(iva);
            Element line = el(doc, inv, NS_CAC, "cac:InvoiceLine");
            cbc(doc, line, "ID", String.valueOf(i + 1));
            Element qty = cbc(doc, line, "InvoicedQuantity", it.getCantidad().stripTrailingZeros().toPlainString());
            qty.setAttribute("unitCode", "94");
            monto(doc, line, "LineExtensionAmount", base);
            Element lt = el(doc, line, NS_CAC, "cac:TaxTotal");
            monto(doc, lt, "TaxAmount", iva);
            Element ls = el(doc, lt, NS_CAC, "cac:TaxSubtotal");
            monto(doc, ls, "TaxableAmount", base);
            monto(doc, ls, "TaxAmount", iva);
            Element lc = el(doc, ls, NS_CAC, "cac:TaxCategory");
            cbc(doc, lc, "Percent", it.getIvaPorcentaje() == null ? "0.00"
                    : it.getIvaPorcentaje().setScale(2, RoundingMode.HALF_UP).toPlainString());
            cbc(doc, el(doc, lc, NS_CAC, "cac:TaxScheme"), "ID", "01");
            Element item = el(doc, line, NS_CAC, "cac:Item");
            cbc(doc, item, "Description", it.getDescripcion());
            cbc(doc, el(doc, item, NS_CAC, "cac:StandardItemIdentification"), "ID",
                    it.getCodigo() == null || it.getCodigo().isBlank() ? "N/A" : it.getCodigo());
            Element price = el(doc, line, NS_CAC, "cac:Price");
            monto(doc, price, "PriceAmount", it.getValorUnitario());
        }
        return doc;
    }

    public String aTexto(Document doc) throws Exception {
        Transformer t = TransformerFactory.newInstance().newTransformer();
        t.setOutputProperty(OutputKeys.ENCODING, "UTF-8");
        t.setOutputProperty(OutputKeys.INDENT, "no");
        StringWriter sw = new StringWriter();
        t.transform(new DOMSource(doc), new StreamResult(sw));
        return sw.toString();
    }

    private void parte(Document doc, Element party, String nombre, String nit, String responsabilidad) {
        cbc(doc, el(doc, party, NS_CAC, "cac:PartyName"), "Name", nombre);
        Element legal = el(doc, party, NS_CAC, "cac:PartyLegalEntity");
        cbc(doc, legal, "RegistrationName", nombre);
        cbc(doc, legal, "CompanyID", nit);
        Element tax = el(doc, party, NS_CAC, "cac:PartyTaxScheme");
        cbc(doc, tax, "RegistrationName", nombre);
        cbc(doc, tax, "CompanyID", nit);
        cbc(doc, tax, "TaxLevelCode", responsabilidad);
    }

    private Element el(Document doc, Element parent, String ns, String qname) {
        Element e = doc.createElementNS(ns, qname);
        parent.appendChild(e);
        return e;
    }

    private Element cbc(Document doc, Element parent, String name, String value) {
        Element e = doc.createElementNS(NS_CBC, "cbc:" + name);
        e.setTextContent(value == null ? "" : value);
        parent.appendChild(e);
        return e;
    }

    private void monto(Document doc, Element parent, String name, BigDecimal v) {
        Element e = cbc(doc, parent, name,
                (v == null ? BigDecimal.ZERO : v).setScale(2, RoundingMode.HALF_UP).toPlainString());
        e.setAttribute("currencyID", "COP");
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }
}
