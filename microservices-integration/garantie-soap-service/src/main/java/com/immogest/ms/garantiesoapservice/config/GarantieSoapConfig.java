package com.immogest.ms.garantiesoapservice.config;

import org.springframework.boot.web.servlet.ServletRegistrationBean;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.ws.config.annotation.EnableWs;
import org.springframework.ws.transport.http.MessageDispatcherServlet;
import org.springframework.ws.wsdl.wsdl11.DefaultWsdl11Definition;
import org.springframework.xml.xsd.SimpleXsdSchema;
import org.springframework.xml.xsd.XsdSchema;

@EnableWs
@Configuration
public class GarantieSoapConfig {

    @Bean
    public ServletRegistrationBean<MessageDispatcherServlet> messageDispatcherServlet(ApplicationContext context) {
        MessageDispatcherServlet servlet = new MessageDispatcherServlet();
        servlet.setApplicationContext(context);
        servlet.setTransformWsdlLocations(true);
        return new ServletRegistrationBean<>(servlet, "/ws/*");
    }

    @Bean(name = "garantie")
    public DefaultWsdl11Definition defaultWsdl11Definition(XsdSchema garantieSchema) {
        DefaultWsdl11Definition wsdl = new DefaultWsdl11Definition();
        wsdl.setPortTypeName("GarantiePort");
        wsdl.setLocationUri("/ws");
        wsdl.setTargetNamespace("http://immogest.com/garantie/soap");
        wsdl.setSchema(garantieSchema);
        return wsdl;
    }

    @Bean
    public XsdSchema garantieSchema() {
        return new SimpleXsdSchema(new ClassPathResource("xsd/garantie.xsd"));
    }
}
