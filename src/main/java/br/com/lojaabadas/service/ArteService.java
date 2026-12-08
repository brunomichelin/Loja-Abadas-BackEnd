package br.com.lojaabadas.service;

import br.com.lojaabadas.dto.Dtos.*;
import br.com.lojaabadas.model.*;
import br.com.lojaabadas.model.Enums.AreaArte;
import br.com.lojaabadas.model.Enums.StatusArte;
import br.com.lojaabadas.model.Enums.TipoArquivo;
import br.com.lojaabadas.repo.Repos.*;
import br.com.lojaabadas.security.UsuarioLogado;
import br.com.lojaabadas.web.ApiException;
import tools.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ArteService {

    private final ArteRepo artes;
    private final ArquivoArteRepo arquivos;
    private final ProdutoRepo produtos;
    private final UsuarioRepo usuarios;
    private final ItemPedidoRepo itens;
    private final ArquivoStorage storage;
    private final ObjectMapper json;

    @Transactional
    public ArteDto criar(UsuarioLogado u, ArteReq r) {
        if (r.produtoId() == null) {
            throw ApiException.invalida("Informe o produto");
        }
        Produto p = produtos.findById(r.produtoId()).filter(Produto::isAtivo)
                .orElseThrow(() -> ApiException.naoEncontrado("Produto não encontrado"));
        if (!p.isPersonalizavel()) {
            throw ApiException.invalida("Este produto não é personalizável");
        }
        Arte a = new Arte();
        a.setUsuario(usuarios.getReferenceById(u.id()));
        a.setProduto(p);
        preencher(a, r);
        artes.save(a);
        salvarPrevias(a, r.previas());
        return paraDto(a);
    }

    @Transactional
    public ArteDto atualizar(UsuarioLogado u, Long id, ArteReq r) {
        Arte a = carregarDoDono(u, id);
        if (!editavel(a)) {
            throw ApiException.conflito("Esta arte já foi enviada para produção e não pode mais ser editada");
        }
        a.setConfirmadaEm(null);
        preencher(a, r);
        salvarPrevias(a, r.previas());
        return paraDto(a);
    }

    @Transactional(readOnly = true)
    public ArteDto obter(UsuarioLogado u, Long id) {
        Arte a = artes.findById(id).orElseThrow(() -> ApiException.naoEncontrado("Arte não encontrada"));
        verificarAcesso(u, a);
        return paraDto(a);
    }

    @Transactional
    public ArteDto uploadArquivo(UsuarioLogado u, Long id, MultipartFile arquivo) {
        Arte a = carregarDoDono(u, id);
        if (!editavel(a)) {
            throw ApiException.conflito("Esta arte não pode mais ser editada");
        }
        long originais = a.getArquivos().stream().filter(x -> x.getTipo() == TipoArquivo.ORIGINAL).count();
        if (originais >= 20) {
            throw ApiException.invalida("Limite de 20 arquivos por arte");
        }
        byte[] bytes;
        try {
            bytes = arquivo.getBytes();
        } catch (IOException e) {
            throw ApiException.invalida("Não foi possível ler o arquivo");
        }
        ArquivoStorage.Salvo s = storage.salvarUpload(bytes);
        ArquivoArte f = new ArquivoArte();
        f.setArte(a);
        f.setCaminho(s.caminho());
        f.setTipoMime(s.tipoMime());
        f.setTamanho(s.tamanho());
        f.setNomeOriginal(nomeSeguro(arquivo.getOriginalFilename()));
        f.setTipo(TipoArquivo.ORIGINAL);
        a.getArquivos().add(f);
        artes.flush();
        return paraDto(a);
    }

    /**
     * Aceite do cliente (RF38): "conferi nomes, números e escrita".
     */
    @Transactional
    public ArteDto confirmar(UsuarioLogado u, Long id) {
        Arte a = carregarDoDono(u, id);
        a.setConfirmadaEm(LocalDateTime.now());
        return paraDto(a);
    }

    @Transactional(readOnly = true)
    public Resource lerArquivo(UsuarioLogado u, Long arquivoId) {
        ArquivoArte f = arquivos.findById(arquivoId).orElseThrow(() -> ApiException.naoEncontrado("Arquivo não encontrado"));
        verificarAcesso(u, f.getArte());
        return storage.ler(f.getCaminho());
    }

    @Transactional(readOnly = true)
    public String tipoArquivo(Long arquivoId) {
        return arquivos.findById(arquivoId).map(ArquivoArte::getTipoMime).orElse("application/octet-stream");
    }

    /**
     * A arte é editável até ser congelada no pagamento, ou quando foi reprovada pelo lojista.
     */
    public boolean editavel(Arte a) {
        if (a.getStatus() == StatusArte.REPROVADA) {
            return true;
        }
        return a.getCongeladaEm() == null && !itens.existsByArteId(a.getId());
    }

    public Arte carregarDoDono(UsuarioLogado u, Long id) {
        Arte a = artes.findById(id).orElseThrow(() -> ApiException.naoEncontrado("Arte não encontrada"));
        if (!a.getUsuario().getId().equals(u.id())) {
            throw ApiException.naoEncontrado("Arte não encontrada");
        }
        return a;
    }

    private void verificarAcesso(UsuarioLogado u, Arte a) {
        if (!u.admin() && !a.getUsuario().getId().equals(u.id())) {
            throw ApiException.naoEncontrado("Arte não encontrada");
        }
    }

    private void preencher(Arte a, ArteReq r) {
        if (r.jsonElementos().length() > 190_000) {
            throw ApiException.invalida("Arte grande demais");
        }
        try {
            json.readTree(r.jsonElementos());
        } catch (Exception e) {
            throw ApiException.invalida("JSON da arte inválido");
        }
        a.setJsonElementos(r.jsonElementos());
        String observacao = r.observacao();
        if (observacao != null) {
            observacao = observacao.trim();
            if (observacao.length() > 2000) {
                throw ApiException.invalida("A observação aceita até 2000 caracteres");
            }
        }
        a.setObservacao(observacao);
        a.getLista().clear();
        if (r.lista() != null) {
            if (r.lista().size() > 500) {
                throw ApiException.invalida("A lista de nomes aceita até 500 linhas");
            }
            for (ListaNomeDto l : r.lista()) {
                ListaNome n = new ListaNome();
                n.setArte(a);
                n.setNome(limitar(l.nome(), 60));
                n.setNumero(limitar(l.numero(), 3));
                n.setTamanho(limitar(l.tamanho(), 10));
                a.getLista().add(n);
            }
        }
    }

    private void salvarPrevias(Arte a, Map<String, String> previas) {
        if (previas == null || previas.isEmpty()) {
            return;
        }
        for (Map.Entry<String, String> e : previas.entrySet()) {
            AreaArte area;
            try {
                area = AreaArte.valueOf(e.getKey());
            } catch (IllegalArgumentException ex) {
                throw ApiException.invalida("Área inválida: " + e.getKey());
            }
            // substitui a prévia anterior da mesma área
            a.getArquivos().removeIf(x -> x.getTipo() == TipoArquivo.PREVIA && x.getArea() == area);
            ArquivoStorage.Salvo s = storage.salvarPrevia(e.getValue());
            ArquivoArte f = new ArquivoArte();
            f.setArte(a);
            f.setCaminho(s.caminho());
            f.setTipoMime(s.tipoMime());
            f.setTamanho(s.tamanho());
            f.setNomeOriginal("previa-" + area.name().toLowerCase() + ".png");
            f.setTipo(TipoArquivo.PREVIA);
            f.setArea(area);
            a.getArquivos().add(f);
        }
        artes.flush();
    }

    public ArteDto paraDto(Arte a) {
        List<ListaNomeDto> lista = a.getLista().stream()
                .map(l -> new ListaNomeDto(l.getNome(), l.getNumero(), l.getTamanho())).toList();
        List<ArquivoDto> arqs = a.getArquivos().stream()
                .map(f -> new ArquivoDto(f.getId(), f.getTipo(), f.getArea(), f.getNomeOriginal())).toList();
        return new ArteDto(a.getId(), a.getProduto().getId(), a.getStatus(), a.getMotivoReprovacao(), a.getVersao(),
                a.getJsonElementos(), a.getObservacao(), a.getConfirmadaEm() != null,
                a.getCongeladaEm() != null, lista, arqs);
    }

    private static String limitar(String s, int max) {
        if (s == null) {
            return null;
        }
        String t = s.trim();
        return t.length() > max ? t.substring(0, max) : t;
    }

    private static String nomeSeguro(String nome) {
        if (nome == null) {
            return "arquivo";
        }
        String n = nome.replaceAll("[^\\w.\\- ]", "_");
        return n.length() > 100 ? n.substring(0, 100) : n;
    }
}
