package br.com.lojaabadas.service;

import br.com.lojaabadas.model.Enums.StatusPix;
import br.com.lojaabadas.model.PagamentoPix;
import br.com.lojaabadas.pix.PixGateway;
import br.com.lojaabadas.repo.Repos.PagamentoPixRepo;
import br.com.lojaabadas.web.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class EstornoPixService {

    private final PagamentoPixRepo pagamentos;
    private final PixGateway gateway;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void estornar(Long pagamentoId, String motivo) {
        PagamentoPix pagamento = pagamentos.findById(pagamentoId)
                .orElseThrow(() -> ApiException.naoEncontrado("Pagamento PIX não encontrado"));
        if (pagamento.getStatus() == StatusPix.ESTORNADO) return;
        if (pagamento.getStatus() != StatusPix.PAGO) {
            throw ApiException.conflito("Só é possível estornar um PIX confirmado");
        }
        if (pagamento.getIdPsp() == null || pagamento.getIdPsp().isBlank()) {
            throw ApiException.conflito("O PIX não possui identificador para estorno");
        }
        gateway.estornar(pagamento.getIdPsp(), pagamento.getValor(), motivo);
        pagamento.setStatus(StatusPix.ESTORNADO);
    }
}
