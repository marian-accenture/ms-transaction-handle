package com.bank.ingestion.adapter.outbound.postgres;

import com.bank.ingestion.adapter.outbound.postgres.entity.IngestedFileEntity;
import com.bank.ingestion.domain.model.FileFormat;
import com.bank.ingestion.domain.model.FileStatus;
import com.bank.ingestion.domain.model.IngestedFile;
import com.bank.ingestion.domain.port.outbound.IngestedFileRepository;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;

@Component
public class IngestedFilePostgresAdapter implements IngestedFileRepository {

    private final IngestedFileJpaRepository ingestedFileJpaRepository;

    public IngestedFilePostgresAdapter(IngestedFileJpaRepository ingestedFileJpaRepository) {
        this.ingestedFileJpaRepository = ingestedFileJpaRepository;
    }

    @Override
    public IngestedFile save(IngestedFile ingestedFile) {
        IngestedFileEntity entity = new IngestedFileEntity();
        entity.setId(ingestedFile.getId());
        entity.setFileName(ingestedFile.getFileName());
        entity.setFileFormat(ingestedFile.getFileFormat().name());
        entity.setStatus(ingestedFile.getStatus().name());
        entity.setChecksum(ingestedFile.getChecksum());
        entity.setFileSizeBytes(ingestedFile.getFileSizeBytes());
        entity.setTotalRows(ingestedFile.getTotalRows());
        entity.setSuccessRows(ingestedFile.getSuccessRows());
        entity.setFailedRows(ingestedFile.getFailedRows());
        entity.setUploadedBy(ingestedFile.getUploadedBy());
        entity.setUploadedAt(ingestedFile.getUploadedAt());
        entity.setProcessedAt(ingestedFile.getProcessedAt());
        return toDomain(ingestedFileJpaRepository.save(entity));
    }

    @Override
    public Optional<IngestedFile> findById(UUID id) {
        return ingestedFileJpaRepository.findById(id).map(this::toDomain);
    }

    @Override
    public boolean existsByChecksum(String checksum) {
        return ingestedFileJpaRepository.existsByChecksum(checksum);
    }

    @Override
    public void updateStatus(UUID id, FileStatus status) {
        ingestedFileJpaRepository.findById(id).ifPresent(entity -> {
            entity.setStatus(status.name());
            ingestedFileJpaRepository.save(entity);
        });
    }

    private IngestedFile toDomain(IngestedFileEntity entity) {
        IngestedFile ingestedFile = new IngestedFile();
        ingestedFile.setId(entity.getId());
        ingestedFile.setFileName(entity.getFileName());
        ingestedFile.setFileFormat(FileFormat.valueOf(entity.getFileFormat()));
        ingestedFile.setStatus(FileStatus.valueOf(entity.getStatus()));
        ingestedFile.setChecksum(entity.getChecksum());
        ingestedFile.setFileSizeBytes(entity.getFileSizeBytes() == null ? 0L : entity.getFileSizeBytes());
        ingestedFile.setTotalRows(entity.getTotalRows() == null ? 0 : entity.getTotalRows());
        ingestedFile.setSuccessRows(entity.getSuccessRows() == null ? 0 : entity.getSuccessRows());
        ingestedFile.setFailedRows(entity.getFailedRows() == null ? 0 : entity.getFailedRows());
        ingestedFile.setUploadedBy(entity.getUploadedBy());
        ingestedFile.setUploadedAt(entity.getUploadedAt());
        ingestedFile.setProcessedAt(entity.getProcessedAt());
        return ingestedFile;
    }
}
