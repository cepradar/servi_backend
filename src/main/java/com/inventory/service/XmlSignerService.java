package com.inventory.service;

import com.inventory.config.DianProperties;
import org.springframework.stereotype.Service;
import org.w3c.dom.Document;
import org.w3c.dom.Node;

import javax.xml.crypto.dsig.*;
import javax.xml.crypto.dsig.dom.DOMSignContext;
import javax.xml.crypto.dsig.keyinfo.KeyInfo;
import javax.xml.crypto.dsig.keyinfo.KeyInfoFactory;
import javax.xml.crypto.dsig.keyinfo.X509Data;
import javax.xml.crypto.dsig.spec.C14NMethodParameterSpec;
import javax.xml.crypto.dsig.spec.TransformParameterSpec;
import java.io.FileInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.cert.X509Certificate;
import java.util.Collections;
import java.util.List;

/**
 * Firma digital enveloped (RSA-SHA256) del XML con el certificado .p12 del emisor.
 * Nota: es XMLDSig; el perfil XAdES-EPES exigido por la DIAN requiere propiedades calificadas adicionales
 * (o delegar la firma al proveedor tecnológico).
 */
@Service
public class XmlSignerService {

    private final DianProperties dian;

    public XmlSignerService(DianProperties dian) {
        this.dian = dian;
    }

    public boolean certificadoConfigurado() {
        String path = dian.getCertificadoPath();
        return path != null && !path.isBlank() && Files.isReadable(Path.of(path));
    }

    /** Firma el documento en su lugar. Lanza excepción si el certificado no es utilizable. */
    public void firmar(Document doc) throws Exception {
        KeyStore ks = KeyStore.getInstance("PKCS12");
        char[] pass = dian.getCertificadoPassword() == null ? new char[0] : dian.getCertificadoPassword().toCharArray();
        try (FileInputStream in = new FileInputStream(dian.getCertificadoPath())) {
            ks.load(in, pass);
        }
        String alias = Collections.list(ks.aliases()).stream().filter(a -> {
            try {
                return ks.isKeyEntry(a);
            } catch (Exception e) {
                return false;
            }
        }).findFirst().orElseThrow(() -> new IllegalStateException("El .p12 no contiene llave privada"));
        PrivateKey key = (PrivateKey) ks.getKey(alias, pass);
        X509Certificate cert = (X509Certificate) ks.getCertificate(alias);

        XMLSignatureFactory fac = XMLSignatureFactory.getInstance("DOM");
        Reference ref = fac.newReference("",
                fac.newDigestMethod(DigestMethod.SHA256, null),
                List.of(fac.newTransform(Transform.ENVELOPED, (TransformParameterSpec) null)),
                null, null);
        SignedInfo si = fac.newSignedInfo(
                fac.newCanonicalizationMethod(CanonicalizationMethod.INCLUSIVE, (C14NMethodParameterSpec) null),
                fac.newSignatureMethod("http://www.w3.org/2001/04/xmldsig-more#rsa-sha256", null),
                List.of(ref));
        KeyInfoFactory kif = fac.getKeyInfoFactory();
        X509Data x509 = kif.newX509Data(List.of(cert));
        KeyInfo ki = kif.newKeyInfo(List.of(x509));

        Node content = doc.getElementsByTagNameNS(UblXmlService.NS_EXT, "ExtensionContent").item(0);
        fac.newXMLSignature(si, ki).sign(new DOMSignContext(key, content));
    }
}
