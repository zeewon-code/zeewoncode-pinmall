package com.zeewoncode.pinmall.task;

import com.rabbitmq.client.Channel;
import com.zeewoncode.pinmall.config.SeckillRabbitConfig;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.rabbit.core.ChannelCallback;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SeckillDlqMonitorTaskTest {

    @Mock
    private RabbitTemplate rabbitTemplate;
    @Mock
    private Channel channel;
    @Mock
    private com.rabbitmq.client.AMQP.Queue.DeclareOk declareOk;

    private final SimpleMeterRegistry meterRegistry = new SimpleMeterRegistry();
    private SeckillDlqMonitorTask task;

    @BeforeEach
    void setUp() throws Exception {
        task = new SeckillDlqMonitorTask(rabbitTemplate, meterRegistry);
        task.initMetrics();
        doAnswer(invocation -> {
            ChannelCallback<?> callback = invocation.getArgument(0);
            return callback.doInRabbit(channel);
        }).when(rabbitTemplate).execute(any(ChannelCallback.class));
    }

    @Test
    void sampleQueriesDlqDepthAndUpdatesGauge() throws Exception {
        when(channel.queueDeclarePassive(SeckillRabbitConfig.DLQ)).thenReturn(declareOk);
        when(declareOk.getMessageCount()).thenReturn(3);

        task.sample();

        verify(channel).queueDeclarePassive(SeckillRabbitConfig.DLQ);
        assertThat(meterRegistry.get("pinmall.seckill.dlq.messages").gauge().value())
                .isEqualTo(3.0);
    }

    @Test
    void sampleFailureKeepsLastValue() throws Exception {
        when(channel.queueDeclarePassive(SeckillRabbitConfig.DLQ)).thenReturn(declareOk);
        when(declareOk.getMessageCount()).thenReturn(2);
        task.sample();

        when(channel.queueDeclarePassive(SeckillRabbitConfig.DLQ))
                .thenThrow(new IOException("broker down"));
        task.sample();

        assertThat(meterRegistry.get("pinmall.seckill.dlq.messages").gauge().value())
                .isEqualTo(2.0);
    }
}
