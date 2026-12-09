package br.com.alc.ecommerce.channel.infrastructure.configuration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.data.convert.ReadingConverter;
import org.springframework.data.convert.WritingConverter;
import org.springframework.data.mongodb.core.convert.MongoCustomConversions;

import java.math.BigInteger;
import java.util.List;

@Configuration
public class MongoConfiguration {

    @Bean
    public MongoCustomConversions mongoCustomConversions() {
        return new MongoCustomConversions(List.of(
                new BigIntegerToStringConverter(),
                new StringToBigIntegerConverter()
        ));
    }

    @WritingConverter
    static class BigIntegerToStringConverter implements Converter<BigInteger, String> {
        @Override
        public String convert(BigInteger source) {
            return source.toString();
        }
    }

    @ReadingConverter
    static class StringToBigIntegerConverter implements Converter<String, BigInteger> {
        @Override
        public BigInteger convert(String source) {
            return new BigInteger(source);
        }
    }
}
