package org.exemple.daretbe.service;

import org.exemple.daretbe.dto.contribution.ProofMetadataDto;
import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

public interface ContributionProofService {

    ProofMetadataDto uploadProof(Long contributionId, MultipartFile file, Long requesterId);

    ProofDownload downloadProof(Long contributionId, Long requesterId);

    ProofMetadataDto getMetadata(Long contributionId, Long requesterId);

    void deleteProof(Long contributionId, Long requesterId);

    record ProofDownload(
            Resource resource, String contentType, String filename, long sizeBytes) {}
}
