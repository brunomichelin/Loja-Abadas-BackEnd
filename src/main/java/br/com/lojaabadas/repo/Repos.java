package br.com.lojaabadas.repo;

import br.com.lojaabadas.model.*;
import br.com.lojaabadas.model.Enums.StatusPedido;
import br.com.lojaabadas.model.Enums.StatusPix;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** Todos os repositórios Spring Data em um só arquivo (habilitado por considerNestedRepositories). */
public final class Repos {
    private Repos() {
    }

    public interface UsuarioRepo extends JpaRepository<Usuario, Long> {
        Optional<Usuario> findByEmailIgnoreCase(String email);

        boolean existsByEmailIgnoreCase(String email);

        boolean existsByCpf(String cpf);

        Optional<Usuario> findByTokenRecuperacao(String token);
    }

    public interface ProdutoRepo extends JpaRepository<Produto, Long> {
        List<Produto> findByAtivoTrue();
    }

    public interface VariacaoRepo extends JpaRepository<Variacao, Long> {
    }

    public interface CarrinhoItemRepo extends JpaRepository<CarrinhoItem, Long> {
        List<CarrinhoItem> findByUsuarioIdOrderByIdAsc(Long usuarioId);

        void deleteByUsuarioId(Long usuarioId);
    }

    public interface ArteRepo extends JpaRepository<Arte, Long> {
    }

    public interface ArquivoArteRepo extends JpaRepository<ArquivoArte, Long> {
    }

    public interface ItemPedidoRepo extends JpaRepository<ItemPedido, Long> {
        boolean existsByArteId(Long arteId);

        List<ItemPedido> findByArteId(Long arteId);

        @Query("select i.produto.nome, sum(i.quantidade), sum(i.quantidade * i.precoUnitario) "
                + "from ItemPedido i where i.pedido.criadoEm >= :de and i.pedido.criadoEm < :ate "
                + "and i.pedido.status in :status group by i.produto.nome order by sum(i.quantidade * i.precoUnitario) desc")
        List<Object[]> vendasPorProduto(@Param("de") LocalDateTime de, @Param("ate") LocalDateTime ate,
                                        @Param("status") Collection<StatusPedido> status);
    }

    public interface PedidoRepo extends JpaRepository<Pedido, Long> {
        List<Pedido> findByUsuarioIdOrderByCriadoEmDesc(Long usuarioId);

        Page<Pedido> findAllByOrderByCriadoEmDesc(Pageable pageable);

        Page<Pedido> findByStatusOrderByCriadoEmDesc(StatusPedido status, Pageable pageable);

        Page<Pedido> findByNumeroContainingIgnoreCaseOrderByCriadoEmDesc(String numero, Pageable pageable);
    }

    public interface PagamentoPixRepo extends JpaRepository<PagamentoPix, Long> {
        Optional<PagamentoPix> findByTxid(String txid);

        List<PagamentoPix> findByPedidoIdOrderByIdDesc(Long pedidoId);

        List<PagamentoPix> findByStatus(StatusPix status);
    }

    public interface EventoWebhookRepo extends JpaRepository<EventoWebhook, Long> {
        boolean existsByEndToEndId(String endToEndId);

        List<EventoWebhook> findByResultadoNotOrderByRecebidoEmDesc(String resultado);
    }
}
