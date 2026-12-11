/*
 * Copyright (c) 2009-2026 jMonkeyEngine
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are
 * met:
 *
 * * Redistributions of source code must retain the above copyright
 *   notice, this list of conditions and the following disclaimer.
 *
 * * Redistributions in binary form must reproduce the above copyright
 *   notice, this list of conditions and the following disclaimer in the
 *   documentation and/or other materials provided with the distribution.
 *
 * * Neither the name of 'jMonkeyEngine' nor the names of its contributors
 *   may be used to endorse or promote products derived from this software
 *   without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS
 * "AS IS" AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED
 * TO, THE IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR
 * PURPOSE ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR
 * CONTRIBUTORS BE LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL,
 * EXEMPLARY, OR CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO,
 * PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR
 * PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF
 * LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING
 * NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.jme3.util.xml;

import java.io.IOException;
import java.io.InputStream;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.parsers.SAXParserFactory;
import org.w3c.dom.Document;
import org.xml.sax.SAXException;
import org.xml.sax.XMLReader;
import org.xml.sax.ext.DefaultHandler2;

/**
 * Factory methods for XML parsers that must not resolve external entities.
 */
public final class SecureXmlFactory {

    private static final String ANDROID_SAX_FACTORY = "org.apache.harmony.xml.parsers.SAXParserFactoryImpl";
    private static final String ANDROID_DOM_FACTORY = "org.apache.harmony.xml.parsers.DocumentBuilderFactoryImpl";
    private static final String EXTERNAL_GENERAL_ENTITIES = "http://xml.org/sax/features/external-general-entities";
    private static final String EXTERNAL_PARAMETER_ENTITIES = "http://xml.org/sax/features/external-parameter-entities";

    private SecureXmlFactory() {
    }

    public static SAXParserFactory createSaxParserFactory()
            throws ParserConfigurationException, SAXException {
        return configureSaxFactory(SAXParserFactory.newInstance());
    }

    private static SAXParserFactory configureSaxFactory(SAXParserFactory factory)
            throws ParserConfigurationException, SAXException {
        factory.setNamespaceAware(true);
        setSaxFeature(factory, XMLConstants.FEATURE_SECURE_PROCESSING, true);
        setSaxFeature(factory, "http://apache.org/xml/features/disallow-doctype-decl", true);
        setSaxFeature(factory, EXTERNAL_GENERAL_ENTITIES, false);
        setSaxFeature(factory, EXTERNAL_PARAMETER_ENTITIES, false);
        setSaxFeature(factory, "http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
        return factory;
    }

    /**
     * Creates a SAX reader that rejects DTDs, including with Android's built-in parser.
     */
    public static XMLReader createXmlReader() throws ParserConfigurationException, SAXException {
        SAXParserFactory factory = SAXParserFactory.newInstance();
        if (!ANDROID_SAX_FACTORY.equals(factory.getClass().getName())) {
            return configureSaxFactory(factory).newSAXParser().getXMLReader();
        }

        /*
         * Android's Expat reader keeps external entities disabled. It reports DTDs
         * via the lexical handler, which can stop parsing at the declaration.
         */
        factory.setNamespaceAware(true);
        factory.setFeature(EXTERNAL_GENERAL_ENTITIES, false);
        factory.setFeature(EXTERNAL_PARAMETER_ENTITIES, false);
        XMLReader reader = factory.newSAXParser().getXMLReader();
        reader.setProperty("http://xml.org/sax/properties/lexical-handler", new DefaultHandler2() {
            @Override
            public void startDTD(String name, String publicId, String systemId) throws SAXException {
                throw new SAXException("DOCTYPE declarations are not allowed");
            }
        });
        return reader;
    }

    public static DocumentBuilderFactory createDocumentBuilderFactory()
            throws ParserConfigurationException {
        return configureDomFactory(DocumentBuilderFactory.newInstance());
    }

    private static DocumentBuilderFactory configureDomFactory(DocumentBuilderFactory factory)
            throws ParserConfigurationException {
        setDocumentFeature(factory, XMLConstants.FEATURE_SECURE_PROCESSING, true);
        setDocumentFeature(factory, "http://apache.org/xml/features/disallow-doctype-decl", true);
        setDocumentFeature(factory, EXTERNAL_GENERAL_ENTITIES, false);
        setDocumentFeature(factory, EXTERNAL_PARAMETER_ENTITIES, false);
        setDocumentFeature(factory, "http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
        factory.setXIncludeAware(false);
        factory.setExpandEntityReferences(false);
        setAttribute(factory, XMLConstants.ACCESS_EXTERNAL_DTD, "");
        setAttribute(factory, XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        return factory;
    }

    /**
     * Parses an XML asset into a DOM without resolving external entities.
     */
    public static Document parseDocument(InputStream input)
            throws IOException, ParserConfigurationException, SAXException {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        if (!ANDROID_DOM_FACTORY.equals(factory.getClass().getName())) {
            return configureDomFactory(factory).newDocumentBuilder().parse(input);
        }

        /*
         * Android's DOM builder leaves KXmlParser's DTD processing disabled.
         * The DOM can still contain the declaration, so reject the document
         * before passing it to an asset loader.
         */
        DocumentBuilder builder = factory.newDocumentBuilder();
        builder.setEntityResolver((publicId, systemId) -> {
            throw new SAXException("External XML entities are not allowed");
        });
        Document document = builder.parse(input);
        if (document.getDoctype() != null) {
            throw new SAXException("DOCTYPE declarations are not allowed");
        }
        return document;
    }

    private static void setSaxFeature(SAXParserFactory factory, String feature, boolean value)
            throws ParserConfigurationException, SAXException {
        factory.setFeature(feature, value);
    }

    private static void setDocumentFeature(DocumentBuilderFactory factory, String feature, boolean value)
            throws ParserConfigurationException {
        factory.setFeature(feature, value);
    }

    private static void setAttribute(DocumentBuilderFactory factory, String name, String value)
            throws ParserConfigurationException {
        try {
            factory.setAttribute(name, value);
        } catch (IllegalArgumentException e) {
            ParserConfigurationException pce = new ParserConfigurationException(
                    "XML parser does not support secure attribute: " + name);
            pce.initCause(e);
            throw pce;
        }
    }
}
