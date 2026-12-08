package br.com.lojaabadas.web;

import br.com.lojaabadas.config.AppProperties;
import br.com.lojaabadas.dto.Dtos.*;
import br.com.lojaabadas.model.Enums.Categoria;
import br.com.lojaabadas.service.CatalogoService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import br.com.lojaabadas.model.Produto;

import java.util.List;

/**
 * Rotas públicas: o visitante vê o catálogo sem login (RF04).
 */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class CatalogoController {

    /**
     * Escala do editor: 1 cm = 10 px (usado pelo front-end para dimensionar as áreas).
     */
    public static final int PX_POR_CM = 10;

    private final CatalogoService catalogo;
    private final AppProperties props;

    @GetMapping("/produtos")
    public List<ProdutoDto> listar(@RequestParam(required = false) Categoria categoria,
                                   @RequestParam(required = false) String q,
                                   @RequestParam(required = false) String ordem) {
        return catalogo.listar(categoria, q, ordem);
    }

    @GetMapping("/produtos/{id}")
    public ProdutoDto obter(@PathVariable Long id) {
        return catalogo.obter(id);
    }

    @GetMapping("/produtos/{id}/imagem")
    public ResponseEntity<byte[]> imagem(@PathVariable Long id) {
        Produto p = catalogo.fotoInfo(id);
        if (p.getImagemDados() == null || p.getImagemDados().length == 0) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(p.getImagemTipoMime()))
                .cacheControl(CacheControl.noCache())
                .body(p.getImagemDados());
    }

    @GetMapping("/config/pix")
    public java.util.Map<String, Object> pixConfig() {
        return java.util.Map.of("chaveEstatica", true,
                "chavePix", br.com.lojaabadas.pix.ChavePixGateway.formatarChave(props.getPix().getChave()),
                "validadeMinutos", props.getPix().getValidadeMinutos());
    }

    @GetMapping("/config/editor")
    public EditorConfigDto editor() {
        AppProperties.Editor e = props.getEditor();
        return new EditorConfigDto(e.getFontes(), e.getCores(), e.getMaxCaracteresTexto(), e.getDpiMinimo(), PX_POR_CM);
    }
}
