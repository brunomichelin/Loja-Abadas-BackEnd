package br.com.lojaabadas.dto;

import br.com.lojaabadas.model.Enums.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** Todos os DTOs de entrada e saída da API. */
public final class Dtos {
    private Dtos() {
    }

    // ---------- Autenticação ----------
    public record CadastroReq(
            @NotBlank String nome,
            @NotBlank String cpf,
            @NotBlank @Email String email,
            @NotBlank String celular,
            @NotBlank @Size(min = 8, max = 72, message = "A senha deve ter de 8 a 72 caracteres") String senha,
            @AssertTrue(message = "É necessário aceitar os termos de uso e a política de privacidade") boolean aceiteTermos) {
    }

    public record LoginReq(@NotBlank @Email String email, @NotBlank String senha) {
    }

    public record UsuarioDto(Long id, String nome, String email, Papel papel) {
    }

    public record AuthResp(String token, UsuarioDto usuario) {
    }

    public record RecuperarReq(@NotBlank @Email String email) {
    }

    public record RedefinirReq(@NotBlank String token,
                               @NotBlank @Size(min = 8, max = 72, message = "A senha deve ter de 8 a 72 caracteres") String senha) {
    }

    // ---------- Catálogo ----------
    public record VariacaoDto(Long id, String tamanho, String cor, String corHex, String sku, BigDecimal precoAdicional) {
    }

    public record AreaDto(Long id, AreaArte area, BigDecimal larguraCm, BigDecimal alturaCm, String imagemBase) {
    }

    public record ProdutoDto(Long id, String nome, String descricao, Categoria categoria, BigDecimal precoBase,
                             boolean personalizavel, int qtdMinima, int prazoProducaoDias, String imagemUrl,
                             boolean ativo, List<VariacaoDto> variacoes, List<AreaDto> areas) {
    }

    public record VariacaoReq(Long id, @NotBlank String tamanho, @NotBlank String cor, String corHex, String sku,
                              @PositiveOrZero BigDecimal precoAdicional) {
    }

    public record AreaReq(@NotNull AreaArte area, @NotNull @Positive BigDecimal larguraCm,
                          @NotNull @Positive BigDecimal alturaCm, String imagemBase) {
    }

    public record ProdutoReq(@NotBlank String nome, String descricao, @NotNull Categoria categoria,
                             @NotNull @Positive BigDecimal precoBase, boolean personalizavel,
                             @Min(1) int qtdMinima, @Min(1) int prazoProducaoDias, String imagemUrl, boolean ativo,
                             @Valid @NotEmpty List<VariacaoReq> variacoes, @Valid List<AreaReq> areas) {
    }

    public record EditorConfigDto(List<String> fontes, List<String> cores, int maxCaracteresTexto, int dpiMinimo,
                                  int pxPorCm) {
    }

    // ---------- Arte ----------
    public record ListaNomeDto(String nome, String numero, String tamanho) {
    }

    public record ArquivoDto(Long id, TipoArquivo tipo, AreaArte area, String nomeOriginal) {
    }

    /** previas: mapa área -> imagem PNG em data URL (base64) gerada pelo editor. */
    public record ArteReq(Long produtoId, @NotBlank String jsonElementos, String observacao,
                          @Valid List<ListaNomeDto> lista, Map<String, String> previas) {
    }

    public record ArteDto(Long id, Long produtoId, StatusArte status, String motivoReprovacao, int versao,
                          String jsonElementos, String observacao, boolean confirmada, boolean congelada,
                          List<ListaNomeDto> lista, List<ArquivoDto> arquivos) {
    }

    public record ConfirmarReq(@AssertTrue(message = "É necessário confirmar que conferiu a arte") boolean confirmo) {
    }

    // ---------- Carrinho ----------
    public record CarrinhoAddReq(@NotNull Long produtoId, @NotNull Long variacaoId, @Min(1) int quantidade,
                                 Long arteId) {
    }

    public record CarrinhoQtdReq(@Min(1) int quantidade) {
    }

    public record CarrinhoItemDto(Long id, Long produtoId, String produtoNome, Long variacaoId, String tamanho,
                                  String cor, int quantidade, BigDecimal precoUnitario, BigDecimal subtotal,
                                  Long arteId, StatusArte arteStatus, int qtdMinima, boolean personalizavel) {
    }

    public record CarrinhoDto(List<CarrinhoItemDto> itens, BigDecimal total) {
    }

    // ---------- Pedido e pagamento ----------
    public record PedidoReq(@NotNull TipoEntrega tipoEntrega, String enderecoEntrega) {
    }

    public record ItemPedidoDto(Long id, Long produtoId, String produtoNome, String tamanho, String cor,
                                int quantidade, BigDecimal precoUnitario, ArteDto arte) {
    }

    public record HistoricoDto(StatusPedido de, StatusPedido para, String usuario, LocalDateTime em, String observacao) {
    }

    public record PixDto(String txid, BigDecimal valor, String qrPayload, LocalDateTime expiraEm, StatusPix status) {
    }

    public record PedidoDto(Long id, String numero, StatusPedido status, BigDecimal total, TipoEntrega tipoEntrega,
                            String enderecoEntrega, LocalDate prazoPrometido, String codigoRastreio,
                            LocalDateTime criadoEm, String clienteNome, String clienteEmail, String clienteCelular,
                            List<ItemPedidoDto> itens, List<HistoricoDto> historico, PixDto pix) {
    }

    public record PedidoResumoDto(Long id, String numero, StatusPedido status, BigDecimal total,
                                  LocalDateTime criadoEm, String clienteNome, int qtdItens) {
    }

    public record StatusPedidoDto(StatusPedido status, StatusPix pixStatus) {
    }

    public record StatusReq(@NotNull StatusPedido status, String observacao, String codigoRastreio) {
    }

    public record ReprovarReq(@NotBlank(message = "Informe o motivo da reprovação") String motivo) {
    }

    public record EstornoReq(@NotBlank(message = "Informe o motivo do estorno") String motivo) {
    }

    public record PageDto<T>(List<T> conteudo, int pagina, int totalPaginas, long totalElementos) {
    }

    // ---------- Webhook, divergências e relatórios ----------
    public record WebhookPixReq(@NotBlank String txid, @NotNull BigDecimal valor, String endToEndId) {
    }

    public record DivergenciaDto(Long id, String txid, String endToEndId, String resultado, LocalDateTime recebidoEm,
                                 String payload) {
    }

    public record VendasLinhaDto(String produto, long quantidade, BigDecimal total) {
    }
}
