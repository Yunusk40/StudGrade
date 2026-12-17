package at.studgrade.results.messaging;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class MessagingConfig {

    public static final String EXCHANGE = "studgrade.submissions";
    public static final String ROUTING_KEY_CREATED = "submission.created";
    public static final String QUEUE = "results.submission-created";

    /** Declared here too (idempotent), so the service starts regardless of startup order. */
    @Bean
    TopicExchange submissionsExchange() {
        return new TopicExchange(EXCHANGE);
    }

    /** Durable queue owned by this service: messages survive a restart of results-service. */
    @Bean
    Queue submissionCreatedQueue() {
        return new Queue(QUEUE, true);
    }

    @Bean
    Binding submissionCreatedBinding(Queue submissionCreatedQueue, TopicExchange submissionsExchange) {
        return BindingBuilder.bind(submissionCreatedQueue).to(submissionsExchange).with(ROUTING_KEY_CREATED);
    }

    /** JSON is mapped onto the listener's parameter type (SubmissionCreatedEvent of this service). */
    @Bean
    MessageConverter jsonMessageConverter() {
        return new JacksonJsonMessageConverter();
    }
}
