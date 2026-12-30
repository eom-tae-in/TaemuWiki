package lab;

import org.springframework.boot.webservices.autoconfigure.*;
import org.springframework.context.annotation.*;
import org.springframework.core.io.ClassPathResource;
import org.springframework.ws.server.endpoint.annotation.*;
import org.springframework.ws.wsdl.wsdl11.DefaultWsdl11Definition;
import org.springframework.xml.xsd.SimpleXsdSchema;
import org.w3c.dom.*;

/** SOAP 쪽. /services 하나로 받고, 봉투 속의 이름을 보고 할 일을 골라요. 약속은 /services/bike.wsdl에 있어요. */
@Endpoint
class Soap {
    static final String NS = "http://example.com/bike";
    final Db db; Soap(Db db) { this.db = db; }

    @PayloadRoot(namespace = NS, localPart = "GetBikeRequest") @ResponsePayload
    Element getBike(@RequestPayload Element ask) throws Exception {
        long id = Long.parseLong(ask.getElementsByTagNameNS(NS, "id").item(0).getTextContent());
        if (id > 200) throw new IllegalArgumentException("없는 자전거");
        Bike b = db.bike(id); Document d = javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder().newDocument();
        Element out = d.createElementNS(NS, "GetBikeResponse");
        for (var f : new String[][] {{"id", "" + b.id()}, {"place", b.place()}, {"battery", "" + b.battery()}}) { var e = d.createElementNS(NS, f[0]); e.setTextContent(f[1]); out.appendChild(e); }
        return out;
    }
}

@Configuration
class SoapConfig {
    @Bean SimpleXsdSchema schema() { return new SimpleXsdSchema(new ClassPathResource("soap/bike.xsd")); }
    @Bean(name = "bike") DefaultWsdl11Definition wsdl(SimpleXsdSchema schema) {
        var w = new DefaultWsdl11Definition(); w.setPortTypeName("BikePort"); w.setLocationUri("/services"); w.setTargetNamespace(Soap.NS); w.setSchema(schema); return w;
    }
}
