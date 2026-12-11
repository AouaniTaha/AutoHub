package tn.esprit.autoloc.garage.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import tn.esprit.autoloc.garage.domain.ExternalRef;

import java.util.Optional;
import java.util.UUID;

public interface ExternalRefRepository extends JpaRepository<ExternalRef, Long> {

    Optional<ExternalRef> findByKindAndLocalId(ExternalRef.Kind kind, UUID localId);

    Optional<ExternalRef> findByKindAndRemoteId(ExternalRef.Kind kind, Long remoteId);

    @Query("select coalesce(max(e.remoteId), 0) from ExternalRef e where e.kind = :kind")
    long maxRemoteId(@Param("kind") ExternalRef.Kind kind);
}
