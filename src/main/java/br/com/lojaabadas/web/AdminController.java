package br.com.lojaabadas.web;

import br.com.lojaabadas.dto.Dtos.*;
import br.com.lojaabadas.model.Enums.StatusPedido;
import br.com.lojaabadas.security.UsuarioLogado;
import br.com.lojaabadas.service.CatalogoService;
import br.com.lojaabadas.service.PedidoService;
import br.com.lojaabadas.service.PixService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

/** Painel do lojista. Todas as rotas exigem ROLE_ADMIN (SecurityConfig). */
@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final CatalogoService catalogo;
    private final PedidoService pedidos;
    private final PixService pix;

    // ----- Produtos (RF60, RF61) -----
    @GetMapping("/produtos")
    public List<ProdutoDto> produtos() {
        return catalogo.listarTodos();
    }

    @PostMapping("/produtos")
    @ResponseStatus(HttpStatus.CREATED)
    public ProdutoDto criarProduto(@Valid @RequestBody ProdutoReq r) {
        return catalogo.criar(r);
    }

    @PutMapping("/produtos/{id}")
    public ProdutoDto atualizarProduto(@PathVariable Long id, @Valid @RequestBody ProdutoReq r) {
        return catalogo.atualizar(id, r);
    }

    @PostMapping(value = "/produtos/{id}/foto", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    public ProdutoDto uploadFotoProduto(@PathVariable Long id, @RequestParam("foto") MultipartFile foto) {
        return catalogo.salvarFoto(id, foto);
    }

    // ----- Pedidos (RF63, RF64, RF66) -----
    @GetMapping("/pedidos")
    public PageDto<PedidoResumoDto> pedidos(@RequestParam(required = false) StatusPedido status,
                                            @RequestParam(required = false) String numero,
                                            @RequestParam(defaultValue = "0") int pagina) {
        return pedidos.listarAdmin(status, numero, pagina);
    }

    @GetMapping("/pedidos/{id}")
    public PedidoDto pedido(@AuthenticationPrincipal UsuarioLogado u, @PathVariable Long id) {
        return pedidos.obter(u, id);
    }

    @PatchMapping("/pedidos/{id}/status")
    public PedidoDto status(@AuthenticationPrincipal UsuarioLogado u, @PathVariable Long id,
                            @Valid @RequestBody StatusReq r) {
        return pedidos.alterarStatus(id, r, u);
    }

    @PostMapping("/pedidos/{id}/pix/confirmar-manual")
    public PedidoDto confirmarPixManual(@AuthenticationPrincipal UsuarioLogado u, @PathVariable Long id) {
        pix.confirmarPagamentoManual(id, u);
        return pedidos.obter(u, id);
    }

    // ----- Arte (RF65) -----
    @PostMapping("/artes/{id}/aprovar")
    public PedidoDto aprovar(@AuthenticationPrincipal UsuarioLogado u, @PathVariable Long id) {
        return pedidos.aprovarArte(id, u);
    }

    @PostMapping("/artes/{id}/reprovar")
    public PedidoDto reprovar(@AuthenticationPrincipal UsuarioLogado u, @PathVariable Long id,
                              @Valid @RequestBody ReprovarReq r) {
        return pedidos.reprovarArte(id, r.motivo(), u);
    }

    // ----- Pagamentos (RF56, RF58) -----
    @PostMapping("/pedidos/{id}/estorno")
    public PedidoDto estorno(@AuthenticationPrincipal UsuarioLogado u, @PathVariable Long id,
                             @Valid @RequestBody EstornoReq r) {
        return pedidos.estornar(id, r.motivo(), u);
    }

    @GetMapping("/divergencias")
    public List<DivergenciaDto> divergencias() {
        return pedidos.divergencias();
    }

    // ----- Relatórios (RF69) -----
    @GetMapping("/relatorios/vendas")
    public List<VendasLinhaDto> vendas(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
                                       @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate) {
        return pedidos.vendas(de, ate);
    }

    @GetMapping("/relatorios/vendas.csv")
    public ResponseEntity<byte[]> vendasCsv(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
                                            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate) {
        StringBuilder sb = new StringBuilder("produto;quantidade;total\n");
        for (VendasLinhaDto l : pedidos.vendas(de, ate)) {
            String nome = l.produto().replace("\"", "\"\"");
            sb.append('"').append(nome).append("\";").append(l.quantidade()).append(';')
                    .append(l.total().toPlainString().replace('.', ',')).append('\n');
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=vendas.csv")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(("﻿" + sb).getBytes(StandardCharsets.UTF_8));
    }
}
