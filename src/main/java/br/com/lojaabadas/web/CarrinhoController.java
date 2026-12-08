package br.com.lojaabadas.web;

import br.com.lojaabadas.dto.Dtos.*;
import br.com.lojaabadas.security.UsuarioLogado;
import br.com.lojaabadas.service.CarrinhoService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/carrinho")
@RequiredArgsConstructor
public class CarrinhoController {

    private final CarrinhoService carrinho;

    @GetMapping
    public CarrinhoDto listar(@AuthenticationPrincipal UsuarioLogado u) {
        return carrinho.listar(u);
    }

    @PostMapping("/itens")
    public CarrinhoDto adicionar(@AuthenticationPrincipal UsuarioLogado u, @Valid @RequestBody CarrinhoAddReq r) {
        return carrinho.adicionar(u, r);
    }

    @PatchMapping("/itens/{id}")
    public CarrinhoDto alterar(@AuthenticationPrincipal UsuarioLogado u, @PathVariable Long id,
                               @Valid @RequestBody CarrinhoQtdReq r) {
        return carrinho.alterarQuantidade(u, id, r);
    }

    @DeleteMapping("/itens/{id}")
    public CarrinhoDto remover(@AuthenticationPrincipal UsuarioLogado u, @PathVariable Long id) {
        return carrinho.remover(u, id);
    }
}
