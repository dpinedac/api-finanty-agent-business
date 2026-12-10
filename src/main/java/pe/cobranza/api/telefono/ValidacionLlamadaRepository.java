package pe.cobranza.api.telefono;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ValidacionLlamadaRepository extends JpaRepository<ValidacionLlamada, Long> {

    boolean existsByCallId(String callId);

    Optional<ValidacionLlamada> findByCallId(String callId);
}
