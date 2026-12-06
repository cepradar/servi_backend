package com.inventory.config;

import org.springframework.beans.factory.InitializingBean;
import org.springframework.stereotype.Component;

/** Hace fallar el arranque si Nequi está habilitado con una configuración incompleta o insegura. */
@Component
public class NequiStartupValidator implements InitializingBean {

    private final NequiProperties properties;

    public NequiStartupValidator(NequiProperties properties) {
        this.properties = properties;
    }

    @Override
    public void afterPropertiesSet() {
        if (properties.isEnabled()) {
            properties.validate();
        }
    }
}
