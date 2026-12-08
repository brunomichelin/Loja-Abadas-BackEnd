package br.com.lojaabadas.service;

import br.com.lojaabadas.config.AppProperties;
import br.com.lojaabadas.web.ApiException;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

/**
 * Guarda os arquivos de arte no disco (RNF04): valida o tipo real pelo conteúdo, limita o tamanho,
 * regrava PNG/JPG (remove metadados EXIF) e rejeita SVG com script.
 */
@Service
public class ArquivoStorage {

    public static final long MAX_BYTES = 10L * 1024 * 1024;

    public record Salvo(String caminho, String tipoMime, long tamanho) {
    }

    private final Path raiz;

    public ArquivoStorage(AppProperties props) throws IOException {
        this.raiz = Path.of(props.getUploadsDir()).toAbsolutePath().normalize();
        Files.createDirectories(raiz);
    }

    /** Valida e grava um arquivo enviado pelo cliente (PNG, JPG, SVG ou PDF). */
    public Salvo salvarUpload(byte[] bytes) {
        if (bytes == null || bytes.length == 0) {
            throw ApiException.invalida("Arquivo vazio");
        }
        if (bytes.length > MAX_BYTES) {
            throw ApiException.invalida("Arquivo maior que 10 MB");
        }
        String tipo = detectarTipo(bytes);
        byte[] limpo = bytes;
        switch (tipo) {
            case "image/png" -> limpo = regravar(bytes, "png");
            case "image/jpeg" -> limpo = regravar(bytes, "jpg");
            case "image/svg+xml" -> validarSvg(bytes);
            default -> { }
        }
        return gravar(limpo, tipo);
    }

    /** Grava a pré-visualização PNG gerada pelo editor (data URL base64). */
    public Salvo salvarPrevia(String dataUrl) {
        if (dataUrl == null || !dataUrl.startsWith("data:image/png;base64,")) {
            throw ApiException.invalida("Prévia inválida");
        }
        byte[] bytes;
        try {
            bytes = java.util.Base64.getDecoder().decode(dataUrl.substring("data:image/png;base64,".length()));
        } catch (IllegalArgumentException e) {
            throw ApiException.invalida("Prévia inválida");
        }
        if (bytes.length > MAX_BYTES || !"image/png".equals(detectarTipo(bytes))) {
            throw ApiException.invalida("Prévia inválida");
        }
        return gravar(bytes, "image/png");
    }

    public Resource ler(String caminho) {
        Path p = raiz.resolve(caminho).normalize();
        if (!p.startsWith(raiz) || !Files.isRegularFile(p)) {
            throw ApiException.naoEncontrado("Arquivo não encontrado");
        }
        return new FileSystemResource(p);
    }

    private Salvo gravar(byte[] bytes, String tipoMime) {
        String ext = switch (tipoMime) {
            case "image/png" -> "png";
            case "image/jpeg" -> "jpg";
            case "image/svg+xml" -> "svg";
            default -> "pdf";
        };
        String nome = UUID.randomUUID() + "." + ext;
        try {
            Files.write(raiz.resolve(nome), bytes);
        } catch (IOException e) {
            throw new IllegalStateException("Falha ao gravar arquivo", e);
        }
        return new Salvo(nome, tipoMime, bytes.length);
    }

    private static String detectarTipo(byte[] b) {
        if (b.length > 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') {
            return "image/png";
        }
        if (b.length > 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        if (b.length > 5 && b[0] == '%' && b[1] == 'P' && b[2] == 'D' && b[3] == 'F') {
            return "application/pdf";
        }
        String inicio = new String(b, 0, Math.min(b.length, 1024), StandardCharsets.UTF_8).toLowerCase();
        if (inicio.contains("<svg")) {
            return "image/svg+xml";
        }
        throw ApiException.invalida("Formato não permitido. Envie PNG, JPG, SVG ou PDF.");
    }

    private static void validarSvg(byte[] b) {
        String s = new String(b, StandardCharsets.UTF_8).toLowerCase();
        if (s.contains("<script") || s.contains("javascript:") || s.contains("<foreignobject")
                || s.matches("(?s).*\\son[a-z]+\\s*=.*") || s.contains("<!entity")) {
            throw ApiException.invalida("SVG com conteúdo não permitido (scripts)");
        }
    }

    private static byte[] regravar(byte[] bytes, String formato) {
        try {
            BufferedImage img = ImageIO.read(new ByteArrayInputStream(bytes));
            if (img == null) {
                throw ApiException.invalida("Imagem corrompida");
            }
            if ("jpg".equals(formato) && img.getType() == BufferedImage.TYPE_CUSTOM) {
                BufferedImage rgb = new BufferedImage(img.getWidth(), img.getHeight(), BufferedImage.TYPE_INT_RGB);
                rgb.getGraphics().drawImage(img, 0, 0, null);
                img = rgb;
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            if (!ImageIO.write(img, formato, out)) {
                throw ApiException.invalida("Imagem não suportada");
            }
            return out.toByteArray();
        } catch (IOException e) {
            throw ApiException.invalida("Imagem corrompida");
        }
    }
}
