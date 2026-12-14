package org.exemple.daretbe.service;

import java.util.List;
import org.exemple.daretbe.dto.round.RoundResponse;
import org.exemple.daretbe.dto.round.StartGroupRequest;

public interface RoundService {

    List<RoundResponse> startGroup(Long groupId, StartGroupRequest request, Long requesterId);

    List<RoundResponse> listRounds(Long groupId, Long requesterId);

    RoundResponse getCurrentRound(Long groupId, Long requesterId);

    RoundResponse closeRound(Long roundId, Long requesterId);
}
