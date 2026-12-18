package at.studgrade.submission.messaging;

import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class MessagingConfig {

    public static final String EXCHANGE = "studgrade.submissions";
    public static final String ROUTING_KEY_CREATED = "submission.created";

    /** The producer only knows the exchange; each consumer declares and binds its own queue. */
    @Bean
    TopicExchange submissionsExchange() {
        return new TopicExchange(EXCHANGE);
    }

    /** Send messages as JSON instead of Java serialization. */
    @Bean
    MessageConverter jsonMessageConverter() {
        return new JacksonJsonMessageConverter();
    }
}
