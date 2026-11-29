package com.jme3.util.xml;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.xml.sax.Attributes;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.XMLReader;
import org.xml.sax.helpers.DefaultHandler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SecureXmlFactoryTest {

    private static final String VALID_XML = "<!-- <!DOCTYPE asset> --><asset>Tea &amp; coffee</asset>";
    private static final String XML_WITH_DOCTYPE = "<!DOCTYPE asset><asset/>";

    @Test
    void saxParsesAnAsset() throws Exception {
        XMLReader reader = SecureXmlFactory.createXmlReader();
        StringBuilder text = new StringBuilder();
        reader.setContentHandler(new DefaultHandler() {
            @Override
            public void startElement(String uri, String localName, String qName, Attributes attributes) {
                assertEquals("asset", localName);
            }

            @Override
            public void characters(char[] ch, int start, int length) {
                text.append(ch, start, length);
            }
        });
        reader.parse(new InputSource(xml(VALID_XML)));
        assertEquals("Tea & coffee", text.toString());
    }

    @Test
    void domParsesAnAsset() throws Exception {
        assertEquals("Tea & coffee", SecureXmlFactory.parseDocument(xml(VALID_XML))
                .getDocumentElement().getTextContent());
    }

    @Test
    void saxRejectsDoctype() throws Exception {
        XMLReader reader = SecureXmlFactory.createXmlReader();
        assertThrows(SAXException.class, () -> reader.parse(new InputSource(xml(XML_WITH_DOCTYPE))));
    }

    @Test
    void domRejectsDoctype() {
        assertThrows(SAXException.class, () -> SecureXmlFactory.parseDocument(xml(XML_WITH_DOCTYPE)));
    }

    private static ByteArrayInputStream xml(String value) {
        return new ByteArrayInputStream(value.getBytes(StandardCharsets.UTF_8));
    }
}
