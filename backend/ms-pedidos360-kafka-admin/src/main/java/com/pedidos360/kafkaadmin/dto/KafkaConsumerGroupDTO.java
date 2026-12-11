package com.pedidos360.kafkaadmin.dto;

import java.util.List;

public record KafkaConsumerGroupDTO(
        String groupId,
        String state,
        String coordinator,
        int membersCount,
        List<MemberInfoDTO> members,
        List<GroupOffsetDTO> offsets
) {
    public record MemberInfoDTO(
            String consumerId,
            String clientId,
            String host,
            List<String> assignedPartitions
    ) {
    }

    public record GroupOffsetDTO(
            String topic,
            int partition,
            long currentOffset,
            long logEndOffset,
            long lag
    ) {
    }
}
