package br.com.lojaabadas.service;

import br.com.lojaabadas.dto.Dtos.*;
import br.com.lojaabadas.model.AreaImprimivel;
import br.com.lojaabadas.model.Enums.Categoria;
import br.com.lojaabadas.model.Produto;
import br.com.lojaabadas.model.Variacao;
import br.com.lojaabadas.repo.Repos.ProdutoRepo;
import br.com.lojaabadas.web.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class CatalogoService {

    private final ProdutoRepo produtos;

    @Transactional
    public ProdutoDto salvarFoto(Long id, MultipartFile arquivo) {
        Produto p = produtos.findById(id).orElseThrow(() -> ApiException.naoEncontrado("Produto não encontrado"));
        if (arquivo == null || arquivo.isEmpty()) {
            throw ApiException.invalida("Selecione uma imagem");
        }
        byte[] bytes;
        try {
            bytes = arquivo.getBytes();
        } catch (java.io.IOException e) {
            throw ApiException.invalida("Não foi possível ler a imagem");
        }
        if (bytes.length > 10L * 1024 * 1024) {
            throw ApiException.invalida("Imagem maior que 10 MB");
        }
        String mime = detectarImagem(bytes);
        p.setImagemDados(bytes);
        p.setImagemTipoMime(mime);
        p.setImagemUrl("/api/produtos/" + id + "/imagem");
        return paraDto(produtos.save(p), true);
    }

    @Transactional(readOnly = true)
    public Produto fotoInfo(Long id) {
        return produtos.findById(id).filter(Produto::isAtivo)
                .orElseThrow(() -> ApiException.naoEncontrado("Produto não encontrado"));
    }

    private static String detectarImagem(byte[] b) {
        if (b.length > 8 && (b[0] & 255) == 137 && b[1] == 80 && b[2] == 78 && b[3] == 71) return "image/png";
        if (b.length > 3 && (b[0] & 255) == 255 && (b[1] & 255) == 216 && (b[2] & 255) == 255) return "image/jpeg";
        if (b.length > 0) {
            String texto = new String(b, java.nio.charset.StandardCharsets.UTF_8);
            if (texto.contains("<svg") && texto.contains("</svg>")) return "image/svg+xml";
        }
        throw ApiException.invalida("Envie uma imagem PNG, JPG ou SVG");
    }

    @Transactional(readOnly = true)
    public List<ProdutoDto> listar(Categoria categoria, String busca, String ordem) {
        String q = busca == null ? "" : busca.trim().toLowerCase(Locale.ROOT);
        Comparator<Produto> cmp = "preco_desc".equals(ordem)
                ? Comparator.comparing(Produto::getPrecoBase).reversed()
                : "preco".equals(ordem)
                ? Comparator.comparing(Produto::getPrecoBase)
                : Comparator.comparing(Produto::getNome, String.CASE_INSENSITIVE_ORDER);
        return produtos.findByAtivoTrue().stream()
                .filter(p -> categoria == null || p.getCategoria() == categoria)
                .filter(p -> q.isEmpty() || p.getNome().toLowerCase(Locale.ROOT).contains(q))
                .sorted(cmp)
                .map(p -> paraDto(p, false))
                .toList();
    }

    @Transactional(readOnly = true)
    public ProdutoDto obter(Long id) {
        Produto p = produtos.findById(id).filter(Produto::isAtivo)
                .orElseThrow(() -> ApiException.naoEncontrado("Produto não encontrado"));
        return paraDto(p, false);
    }

    // ---------- Administração ----------

    @Transactional(readOnly = true)
    public List<ProdutoDto> listarTodos() {
        return produtos.findAll().stream().map(p -> paraDto(p, true)).toList();
    }

    @Transactional
    public ProdutoDto criar(ProdutoReq r) {
        Produto p = new Produto();
        aplicar(p, r);
        return paraDto(produtos.save(p), true);
    }

    @Transactional
    public ProdutoDto atualizar(Long id, ProdutoReq r) {
        Produto p = produtos.findById(id).orElseThrow(() -> ApiException.naoEncontrado("Produto não encontrado"));
        aplicar(p, r);
        return paraDto(p, true);
    }

    private void aplicar(Produto p, ProdutoReq r) {
        p.setNome(r.nome().trim());
        p.setDescricao(r.descricao());
        p.setCategoria(r.categoria());
        p.setPrecoBase(r.precoBase());
        p.setPersonalizavel(r.personalizavel());
        p.setQtdMinima(r.qtdMinima());
        p.setPrazoProducaoDias(r.prazoProducaoDias());
        p.setImagemUrl(r.imagemUrl());
        p.setAtivo(r.ativo());

        // variações: com id = atualiza; sem id = cria; ausentes = desativa (pedidos antigos continuam válidos)
        for (Variacao v : p.getVariacoes()) {
            boolean presente = r.variacoes().stream().anyMatch(x -> v.getId() != null && v.getId().equals(x.id()));
            if (!presente) {
                v.setAtiva(false);
            }
        }
        for (VariacaoReq vr : r.variacoes()) {
            Variacao v = vr.id() == null ? null : p.getVariacoes().stream()
                    .filter(x -> x.getId().equals(vr.id())).findFirst()
                    .orElseThrow(() -> ApiException.invalida("Variação inexistente: " + vr.id()));
            if (v == null) {
                v = new Variacao();
                v.setProduto(p);
                p.getVariacoes().add(v);
            }
            v.setAtiva(true);
            v.setTamanho(vr.tamanho().trim());
            v.setCor(vr.cor().trim());
            v.setCorHex(vr.corHex());
            v.setSku(vr.sku());
            v.setPrecoAdicional(vr.precoAdicional() == null ? BigDecimal.ZERO : vr.precoAdicional());
        }

        // áreas imprimíveis: substituídas por completo
        p.getAreas().clear();
        if (r.areas() != null) {
            for (AreaReq ar : r.areas()) {
                AreaImprimivel a = new AreaImprimivel();
                a.setProduto(p);
                a.setArea(ar.area());
                a.setLarguraCm(ar.larguraCm());
                a.setAlturaCm(ar.alturaCm());
                a.setImagemBase(ar.imagemBase());
                p.getAreas().add(a);
            }
        }
        if (p.isPersonalizavel() && p.getAreas().isEmpty()) {
            throw ApiException.invalida("Produto personalizável precisa de ao menos uma área imprimível");
        }
    }

    public ProdutoDto paraDto(Produto p, boolean incluirInativas) {
        List<VariacaoDto> vars = p.getVariacoes().stream()
                .filter(v -> incluirInativas || v.isAtiva())
                .map(v -> new VariacaoDto(v.getId(), v.getTamanho(), v.getCor(), v.getCorHex(), v.getSku(), v.getPrecoAdicional()))
                .toList();
        List<AreaDto> areas = p.getAreas().stream()
                .map(a -> new AreaDto(a.getId(), a.getArea(), a.getLarguraCm(), a.getAlturaCm(), a.getImagemBase()))
                .toList();
        String imagemUrl = p.getImagemDados() != null && p.getImagemDados().length > 0
                ? "/api/produtos/" + p.getId() + "/imagem"
                : p.getImagemUrl();
        return new ProdutoDto(p.getId(), p.getNome(), p.getDescricao(), p.getCategoria(), p.getPrecoBase(),
                p.isPersonalizavel(), p.getQtdMinima(), p.getPrazoProducaoDias(), imagemUrl, p.isAtivo(), vars, areas);
    }
}
