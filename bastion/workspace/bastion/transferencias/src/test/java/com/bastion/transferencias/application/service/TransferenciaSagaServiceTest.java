package com.bastion.transferencias.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Currency;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.bastion.eventos.contrato.Evento;
import com.bastion.eventos.contrato.TiposEvento;
import com.bastion.transferencias.application.port.out.EventoOutboxPort;
import com.bastion.transferencias.application.port.out.TransferenciaRepository;
import com.bastion.transferencias.domain.model.EstadoTransferencia;
import com.bastion.transferencias.domain.model.Transferencia;

class TransferenciaSagaServiceTest {
    @Test
    void flujoCompletoEsIdempotenteAnteLaReentregaDeResultadosKafka() {
        ContextoSaga contexto = new ContextoSaga();
        Transferencia transferencia = contexto.solicitar();

        contexto.procesarAprobacion(transferencia.id());
        contexto.procesarAprobacion(transferencia.id());
        contexto.procesarDebitoRealizado(transferencia.id());
        contexto.procesarDebitoRealizado(transferencia.id());
        contexto.procesarCreditoRealizado(transferencia.id());
        contexto.procesarCreditoRealizado(transferencia.id());

        assertThat(contexto.transferencia(transferencia.id()).estado())
                .isEqualTo(EstadoTransferencia.COMPLETADA);
        assertThat(contexto.tiposEvento()).containsExactly(
                TiposEvento.TRANSFERENCIA_SOLICITADA,
                TiposEvento.DEBITO_SOLICITADO,
                TiposEvento.CREDITO_SOLICITADO,
                TiposEvento.TRANSFERENCIA_COMPLETADA
        );
    }

    @Test
    void flujoCompensadoEsIdempotenteAnteLaReentregaDeResultadosKafka() {
        ContextoSaga contexto = new ContextoSaga();
        Transferencia transferencia = contexto.solicitar();

        contexto.procesarAprobacion(transferencia.id());
        contexto.procesarDebitoRealizado(transferencia.id());
        contexto.procesarCreditoRechazado(transferencia.id());
        contexto.procesarCreditoRechazado(transferencia.id());
        contexto.procesarCompensacionRealizada(transferencia.id());
        contexto.procesarCompensacionRealizada(transferencia.id());

        assertThat(contexto.transferencia(transferencia.id()).estado())
                .isEqualTo(EstadoTransferencia.COMPENSADA);
        assertThat(contexto.tiposEvento()).containsExactly(
                TiposEvento.TRANSFERENCIA_SOLICITADA,
                TiposEvento.DEBITO_SOLICITADO,
                TiposEvento.CREDITO_SOLICITADO,
                TiposEvento.COMPENSACION_SOLICITADA,
                TiposEvento.TRANSFERENCIA_COMPENSADA
        );
    }

    private static final class ContextoSaga implements TransferenciaRepository, EventoOutboxPort {
        private final Map<UUID, Transferencia> transferencias = new HashMap<>();
        private final List<Evento<?>> eventos = new ArrayList<>();
        private final UUID cuentaOrigenId = UUID.randomUUID();
        private final UUID cuentaDestinoId = UUID.randomUUID();
        private UUID correlationId;

        private Transferencia solicitar() {
            Transferencia transferencia = new SolicitarTransferenciaService(this, this).ejecutar(
                    cuentaOrigenId,
                    cuentaDestinoId,
                    new BigDecimal("10.00"),
                    Currency.getInstance("EUR")
            );
            correlationId = transferencia.id();
            return transferencia;
        }

        private void procesarAprobacion(UUID id) {
            new ProcesarTransferenciaAprobadaService(this, this).ejecutar(id, correlationId);
        }

        private void procesarDebitoRealizado(UUID id) {
            new ProcesarDebitoRealizadoService(this, this).ejecutar(id, correlationId);
        }

        private void procesarCreditoRealizado(UUID id) {
            new ProcesarCreditoRealizadoService(this, this).ejecutar(id, correlationId);
        }

        private void procesarCreditoRechazado(UUID id) {
            new ProcesarCreditoRechazadoService(this, this)
                    .ejecutar(id, "Cuenta destino inexistente", correlationId);
        }

        private void procesarCompensacionRealizada(UUID id) {
            new ProcesarCompensacionRealizadaService(this, this).ejecutar(id, correlationId);
        }

        private Transferencia transferencia(UUID id) {
            return transferencias.get(id);
        }

        private List<String> tiposEvento() {
            return eventos.stream().map(Evento::eventType).toList();
        }

        @Override
        public Transferencia guardar(Transferencia transferencia) {
            transferencias.put(transferencia.id(), transferencia);
            return transferencia;
        }

        @Override
        public Optional<Transferencia> buscarPorId(UUID transferenciaId) {
            return Optional.ofNullable(transferencias.get(transferenciaId));
        }

        @Override
        public void registrar(Evento<?> evento) {
            eventos.add(evento);
        }
    }
}
