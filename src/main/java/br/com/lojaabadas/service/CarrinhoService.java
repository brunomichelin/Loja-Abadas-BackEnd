package br.com.lojaabadas.service;

import br.com.lojaabadas.dto.Dtos.*;
import br.com.lojaabadas.model.*;
import br.com.lojaabadas.repo.Repos.*;
import br.com.lojaabadas.security.UsuarioLogado;
import br.com.lojaabadas.web.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
public class CarrinhoService {

    private final CarrinhoItemRepo carrinho;
    private final ProdutoRepo produtos;
    private final VariacaoRepo variacoes;
    private final ArteRepo artes;
    private final UsuarioRepo usuarios;

    public static BigDecimal precoUnitario(Produto p, Variacao v) {
        return p.getPrecoBase().add(v.getPrecoAdicional() == null ? BigDecimal.ZERO : v.getPrecoAdicional());
    }

    @Transactional(readOnly = true)
    public CarrinhoDto listar(UsuarioLogado u) {
        return montar(u.id());
    }

    @Transactional
    public CarrinhoDto adicionar(UsuarioLogado u, CarrinhoAddReq r) {
        Produto p = produtos.findById(r.produtoId()).filter(Produto::isAtivo)
                .orElseThrow(() -> ApiException.naoEncontrado("Produto não encontrado"));
        Variacao v = variacoes.findById(r.variacaoId())
                .filter(x -> x.isAtiva() && x.getProduto().getId().equals(p.getId()))
                .orElseThrow(() -> ApiException.invalida("Variação inválida para este produto"));
        validarQuantidade(p, r.quantidade());

        Arte arte = null;
        if (p.isPersonalizavel()) {
            if (r.arteId() == null) {
                throw ApiException.invalida("Monte a arte da camiseta antes de adicionar ao carrinho");
            }
            arte = artes.findById(r.arteId())
                    .filter(a -> a.getUsuario().getId().equals(u.id()) && a.getProduto().getId().equals(p.getId()))
                    .orElseThrow(() -> ApiException.invalida("Arte inválida"));
            if (!arte.getLista().isEmpty() && arte.getLista().size() != r.quantidade()) {
                throw ApiException.invalida("A quantidade deve ser igual ao número de linhas da lista de nomes ("
                        + arte.getLista().size() + ")");
            }
        }
        CarrinhoItem i = new CarrinhoItem();
        i.setUsuario(usuarios.getReferenceById(u.id()));
        i.setProduto(p);
        i.setVariacao(v);
        i.setQuantidade(r.quantidade());
        i.setArte(arte);
        carrinho.save(i);
        return montar(u.id());
    }

    @Transactional
    public CarrinhoDto alterarQuantidade(UsuarioLogado u, Long itemId, CarrinhoQtdReq r) {
        CarrinhoItem i = doDono(u, itemId);
        validarQuantidade(i.getProduto(), r.quantidade());
        if (i.getArte() != null && !i.getArte().getLista().isEmpty() && i.getArte().getLista().size() != r.quantidade()) {
            throw ApiException.invalida("A quantidade deve ser igual ao número de linhas da lista de nomes ("
                    + i.getArte().getLista().size() + ")");
        }
        i.setQuantidade(r.quantidade());
        return montar(u.id());
    }

    @Transactional
    public CarrinhoDto remover(UsuarioLogado u, Long itemId) {
        carrinho.delete(doDono(u, itemId));
        return montar(u.id());
    }

    private CarrinhoItem doDono(UsuarioLogado u, Long itemId) {
        return carrinho.findById(itemId).filter(i -> i.getUsuario().getId().equals(u.id()))
                .orElseThrow(() -> ApiException.naoEncontrado("Item não encontrado"));
    }

    private void validarQuantidade(Produto p, int qtd) {
        if (qtd < p.getQtdMinima()) {
            throw ApiException.invalida("Quantidade mínima para este produto: " + p.getQtdMinima());
        }
        if (qtd > 1000) {
            throw ApiException.invalida("Quantidade máxima por item: 1000");
        }
    }

    private CarrinhoDto montar(Long usuarioId) {
        List<CarrinhoItemDto> dtos = carrinho.findByUsuarioIdOrderByIdAsc(usuarioId).stream().map(i -> {
            BigDecimal preco = precoUnitario(i.getProduto(), i.getVariacao());
            return new CarrinhoItemDto(i.getId(), i.getProduto().getId(), i.getProduto().getNome(),
                    i.getVariacao().getId(), i.getVariacao().getTamanho(), i.getVariacao().getCor(), i.getQuantidade(),
                    preco, preco.multiply(BigDecimal.valueOf(i.getQuantidade())),
                    i.getArte() == null ? null : i.getArte().getId(),
                    i.getArte() == null ? null : i.getArte().getStatus(),
                    i.getProduto().getQtdMinima(), i.getProduto().isPersonalizavel());
        }).toList();
        BigDecimal total = dtos.stream().map(CarrinhoItemDto::subtotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new CarrinhoDto(dtos, total);
    }
}
