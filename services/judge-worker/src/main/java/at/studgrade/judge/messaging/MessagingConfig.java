package at.studgrade.judge.messaging;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * <pre>
 * studgrade.submissions --submission.created--> judge.jobs  (all workers share this queue = competing consumers)
 *                                                    | rejected after retries
 *                                                    v
 *                                 studgrade.dlx --> judge.jobs.dlq
 * worker --result.judged--> studgrade.results  (results-service binds its own queue)
 * </pre>
 */
@Configuration
public class MessagingConfig {

    public static final String SUBMISSIONS_EXCHANGE = "studgrade.submissions";
    public static final String ROUTING_KEY_CREATED = "submission.created";
    public static final String JOB_QUEUE = "judge.jobs";

    public static final String DEAD_LETTER_EXCHANGE = "studgrade.dlx";
    public static final String DEAD_LETTER_QUEUE = "judge.jobs.dlq";

    public static final String RESULTS_EXCHANGE = "studgrade.results";
    public static final String ROUTING_KEY_JUDGED = "result.judged";

    @Bean
    TopicExchange submissionsExchange() {
        return new TopicExchange(SUBMISSIONS_EXCHANGE);
    }

    /** Durable job queue; failed jobs are moved to the dead-letter exchange instead of being retried forever. */
    @Bean
    Queue jobQueue() {
        return QueueBuilder.durable(JOB_QUEUE)
                .deadLetterExchange(DEAD_LETTER_EXCHANGE)
                .deadLetterRoutingKey(DEAD_LETTER_QUEUE)
                .build();
    }

    @Bean
    Binding jobBinding(Queue jobQueue, TopicExchange submissionsExchange) {
        return BindingBuilder.bind(jobQueue).to(submissionsExchange).with(ROUTING_KEY_CREATED);
    }

    @Bean
    DirectExchange deadLetterExchange() {
        return new DirectExchange(DEAD_LETTER_EXCHANGE);
    }

    @Bean
    Queue deadLetterQueue() {
        return QueueBuilder.durable(DEAD_LETTER_QUEUE).build();
    }

    @Bean
    Binding deadLetterBinding(Queue deadLetterQueue, DirectExchange deadLetterExchange) {
        return BindingBuilder.bind(deadLetterQueue).to(deadLetterExchange).with(DEAD_LETTER_QUEUE);
    }

    @Bean
    TopicExchange resultsExchange() {
        return new TopicExchange(RESULTS_EXCHANGE);
    }

    @Bean
    MessageConverter jsonMessageConverter() {
        return new JacksonJsonMessageConverter();
    }
}
