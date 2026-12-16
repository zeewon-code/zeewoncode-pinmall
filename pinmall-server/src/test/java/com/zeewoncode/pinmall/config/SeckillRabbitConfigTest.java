package com.zeewoncode.pinmall.config;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.Queue;

import java.util.Collection;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SeckillRabbitConfigTest {

    @Test
    void retryTopologyDeclaresThreeDelayedQueuesDeadLetteringBackToOrderQueue() {
        SeckillRabbitConfig config = new SeckillRabbitConfig();

        Declarables declarables = config.seckillRetryTopology();
        Collection<Queue> queues = declarables.getDeclarablesByType(Queue.class);
        Collection<Binding> bindings = declarables.getDeclarablesByType(Binding.class);

        assertThat(queues).hasSize(SeckillRabbitConfig.MAX_RETRIES);
        assertThat(bindings).hasSize(SeckillRabbitConfig.MAX_RETRIES);
        Map<String, Queue> queueByName = queues.stream()
                .collect(Collectors.toMap(Queue::getName, Function.identity()));
        int[] expectedTtl = {1000, 5000, 15000};
        for (int i = 1; i <= SeckillRabbitConfig.MAX_RETRIES; i++) {
            Queue queue = queueByName.get(SeckillRabbitConfig.retryQueueName(i));
            assertThat(queue).isNotNull();
            assertThat(queue.isDurable()).isTrue();
            assertThat(queue.getArguments())
                    .containsEntry("x-message-ttl", expectedTtl[i - 1])
                    .containsEntry("x-dead-letter-exchange", SeckillRabbitConfig.EXCHANGE)
                    .containsEntry("x-dead-letter-routing-key", SeckillRabbitConfig.ORDER_ROUTING_KEY);
            String routingKey = SeckillRabbitConfig.retryRoutingKey(i);
            assertThat(bindings).anySatisfy(binding -> {
                assertThat(binding.getExchange()).isEqualTo(SeckillRabbitConfig.EXCHANGE);
                assertThat(binding.getDestination()).isEqualTo(queue.getName());
                assertThat(binding.getRoutingKey()).isEqualTo(routingKey);
            });
        }
    }

    @Test
    void retryRoutingKeyRejectsOutOfRange() {
        assertThatThrownBy(() -> SeckillRabbitConfig.retryRoutingKey(0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> SeckillRabbitConfig.retryRoutingKey(SeckillRabbitConfig.MAX_RETRIES + 1))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
