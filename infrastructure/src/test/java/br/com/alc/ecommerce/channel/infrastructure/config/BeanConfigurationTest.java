package br.com.alc.ecommerce.channel.infrastructure.config;

import br.com.alc.ecommerce.channel.core.service.generator.OrderGeneratorService;
import br.com.alc.ecommerce.channel.core.service.generator.ZipCodeGeneratorService;
import br.com.alc.ecommerce.channel.core.service.generator.impl.OrderGeneratorServiceImpl;
import br.com.alc.ecommerce.channel.core.service.generator.impl.ZipCodeGeneratorServiceImpl;
import br.com.alc.ecommerce.channel.core.service.watch.WatchService;
import br.com.alc.ecommerce.channel.core.service.watch.impl.RealWatchService;
import br.com.alc.ecommerce.channel.infrastructure.configuration.BeanConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertTrue;

@SuppressWarnings("java:S5786") // Public required for JUnit test suite
@ExtendWith(MockitoExtension.class)
public class BeanConfigurationTest {

    @Test
    void whenExecutingZipCodeGeneratorServiceMethodThenShouldReturnAnInstanceOfZipCodeGeneratorServiceImpl() {
        BeanConfiguration beanConfiguration = new BeanConfiguration();
        ZipCodeGeneratorService zipCodeGeneratorService = beanConfiguration.zipCodeGeneratorService();
        assertTrue(zipCodeGeneratorService instanceof ZipCodeGeneratorServiceImpl, "Should return an instance of ZipCodeGeneratorServiceImpl");
    }

    @Test
    void whenExecutingOrderGeneratorServiceMethodThenShouldReturnAnInstanceOfOrderGeneratorServiceImpl() {
        BeanConfiguration beanConfiguration = new BeanConfiguration();
        OrderGeneratorService orderGeneratorService = beanConfiguration.orderGeneratorService(beanConfiguration.watchService());
        assertTrue(orderGeneratorService instanceof OrderGeneratorServiceImpl, "Should return an instance of OrderGeneratorServiceImpl");
    }

    @Test
    void whenExecutingWatchServiceMethodThenShouldReturnAnInstanceOfRealWatchService() {
        BeanConfiguration beanConfiguration = new BeanConfiguration();
        WatchService watchService = beanConfiguration.watchService();
        assertTrue(watchService instanceof RealWatchService, "Should return an instance of RealWatchService");
    }
}