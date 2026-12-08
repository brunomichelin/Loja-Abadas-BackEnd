package br.com.lojaabadas.web;

import br.com.lojaabadas.dto.Dtos.*;
import br.com.lojaabadas.security.UsuarioLogado;
import br.com.lojaabadas.service.ArteService;
import br.com.lojaabadas.service.PedidoService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class ArteController {

    private final ArteService artes;
    private final PedidoService pedidos;

    @PostMapping("/artes")
    @ResponseStatus(HttpStatus.CREATED)
    public ArteDto criar(@AuthenticationPrincipal UsuarioLogado u, @Valid @RequestBody ArteReq r) {
        return artes.criar(u, r);
    }

    @PutMapping("/artes/{id}")
    public ArteDto atualizar(@AuthenticationPrincipal UsuarioLogado u, @PathVariable Long id,
                             @Valid @RequestBody ArteReq r) {
        return artes.atualizar(u, id, r);
    }

    @GetMapping("/artes/{id}")
    public ArteDto obter(@AuthenticationPrincipal UsuarioLogado u, @PathVariable Long id) {
        return artes.obter(u, id);
    }

    @PostMapping(value = "/artes/{id}/arquivos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ArteDto upload(@AuthenticationPrincipal UsuarioLogado u, @PathVariable Long id,
                          @RequestParam("arquivo") MultipartFile arquivo) {
        return artes.uploadArquivo(u, id, arquivo);
    }

    /** RF38: aceite "conferi nomes, números e escrita". */
    @PostMapping("/artes/{id}/confirmar")
    public ArteDto confirmar(@AuthenticationPrincipal UsuarioLogado u, @PathVariable Long id,
                             @Valid @RequestBody ConfirmarReq r) {
        return artes.confirmar(u, id);
    }

    /** Cliente reenvia a arte corrigida depois de uma reprovação. */
    @PostMapping("/artes/{id}/reenviar")
    public PedidoDto reenviar(@AuthenticationPrincipal UsuarioLogado u, @PathVariable Long id,
                              @Valid @RequestBody ConfirmarReq r) {
        return pedidos.reenviarArte(u, id);
    }

    /** Arquivo de arte (original ou prévia): só o dono ou o administrador. */
    @GetMapping("/arquivos/{id}")
    public ResponseEntity<Resource> arquivo(@AuthenticationPrincipal UsuarioLogado u, @PathVariable Long id) {
        Resource r = artes.lerArquivo(u, id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(artes.tipoArquivo(id)))
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline")
                .header("X-Content-Type-Options", "nosniff")
                .header("Content-Security-Policy", "default-src 'none'; style-src 'unsafe-inline'")
                .body(r);
    }
}
