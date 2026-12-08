package br.com.lojaabadas.web;

import br.com.lojaabadas.dto.Dtos.*;
import br.com.lojaabadas.security.UsuarioLogado;
import br.com.lojaabadas.service.PedidoService;
import br.com.lojaabadas.service.PixService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/pedidos")
@RequiredArgsConstructor
public class PedidoController {

    private final PedidoService pedidos;
    private final PixService pix;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PedidoDto criar(@AuthenticationPrincipal UsuarioLogado u, @Valid @RequestBody PedidoReq r) {
        return pedidos.criar(u, r);
    }

    @GetMapping
    public List<PedidoResumoDto> listar(@AuthenticationPrincipal UsuarioLogado u) {
        return pedidos.listar(u);
    }

    @GetMapping("/{id}")
    public PedidoDto obter(@AuthenticationPrincipal UsuarioLogado u, @PathVariable Long id) {
        return pedidos.obter(u, id);
    }

    @PostMapping("/{id}/cancelar")
    public PedidoDto cancelar(@AuthenticationPrincipal UsuarioLogado u, @PathVariable Long id) {
        return pedidos.cancelar(u, id);
    }

    /** Gera (ou devolve) a cobrança PIX do pedido. */
    @PostMapping("/{id}/pix")
    public PixDto gerarPix(@AuthenticationPrincipal UsuarioLogado u, @PathVariable Long id) {
        return pix.gerar(u, id);
    }

    /** Botão "Já paguei": consulta o PSP agora. */
    @PostMapping("/{id}/pix/verificar")
    public StatusPedidoDto verificar(@AuthenticationPrincipal UsuarioLogado u, @PathVariable Long id) {
        return pix.verificar(u, id);
    }

    /** Usado no polling da tela de pagamento (RF54). */
    @GetMapping("/{id}/status")
    public StatusPedidoDto status(@AuthenticationPrincipal UsuarioLogado u, @PathVariable Long id) {
        return pedidos.status(u, id);
    }
}
