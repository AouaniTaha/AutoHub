package tn.esprit.autoloc.garage.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.autoloc.garage.domain.ExternalRef;
import tn.esprit.autoloc.garage.repository.ExternalRefRepository;

import java.util.UUID;

/**
 * Translates Garage UUIDs into the Long ids APPOINTMENT expects, and back.
 *
 * <p>Remote ids are allocated as {@code max(remote_id) + 1} per kind, so a value
 * is never reused after a row is deleted, and the mapping survives restarts.
 */
@Service
@Transactional
public class ExternalRefService {

    private final ExternalRefRepository repository;

    public ExternalRefService(ExternalRefRepository repository) {
        this.repository = repository;
    }

    public long remoteId(ExternalRef.Kind kind, UUID localId) {
        return repository.findByKindAndLocalId(kind, localId)
                .map(ExternalRef::getRemoteId)
                .orElseGet(() -> {
                    long allocated = repository.maxRemoteId(kind) + 1;
                    ExternalRef ref = new ExternalRef();
                    ref.setKind(kind);
                    ref.setLocalId(localId);
                    ref.setRemoteId(allocated);
                    repository.saveAndFlush(ref);
                    return allocated;
                });
    }

    public UUID localId(ExternalRef.Kind kind, Long remoteId) {
        if (remoteId == null) {
            return null;
        }
        return repository.findByKindAndRemoteId(kind, remoteId)
                .map(ExternalRef::getLocalId)
                .orElse(null);
    }
}
