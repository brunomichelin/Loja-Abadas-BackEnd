package br.com.lojaabadas.pix;

import br.com.lojaabadas.config.AppProperties;
import br.com.lojaabadas.web.ApiException;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.Optional;

/** Gera QR Codes PIX estáticos para uma chave de celular; a confirmação é manual. */
@Component
public class ChavePixGateway implements PixGateway {

    private final AppProperties props;

    public ChavePixGateway(AppProperties props) {
        this.props = props;
    }

    @Override
    public PixCobranca criar(String txid, BigDecimal valor, int validadeSegundos, String descricao) {
        String conta = tlv("00", "br.gov.bcb.pix")
                + tlv("01", normalizarChave(props.getPix().getChave()));
        String payload = tlv("00", "01")
                + tlv("01", "11")
                + tlv("26", conta)
                + tlv("52", "0000")
                + tlv("53", "986")
                + tlv("54", valor.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString())
                + tlv("58", "BR")
                + tlv("59", limpar(props.getPix().getNomeRecebedor(), 25))
                + tlv("60", limpar(props.getPix().getCidade(), 15))
                + tlv("62", tlv("05", txid.substring(0, Math.min(txid.length(), 25))))
                + "6304";
        return new PixCobranca(payload + String.format("%04X", crc16(payload)), "chave-" + txid);
    }

    public boolean payloadAtual(String payload, String txid, BigDecimal valor) {
        return criar(txid, valor, 0, "").qrPayload().equals(payload);
    }

    @Override
    public Optional<PixConfirmacao> consultar(String txid) {
        return Optional.empty();
    }

    @Override
    public void estornar(String endToEndId, BigDecimal valor, String motivo) {
        throw ApiException.conflito("Esta chave PIX não permite estorno automático. Faça a devolução pelo banco e registre-a manualmente.");
    }

    public static String normalizarChave(String chave) {
        String digitos = chave == null ? "" : chave.replaceAll("\\D", "");
        if (digitos.length() == 11) digitos = "55" + digitos;
        if (digitos.length() != 13 || !digitos.startsWith("55")) {
            throw ApiException.conflito("Configure PIX_CHAVE com um celular brasileiro, por exemplo +5511966252883.");
        }
        return "+" + digitos;
    }

    public static String formatarChave(String chave) {
        String digitos = normalizarChave(chave).substring(1);
        return "+55 (" + digitos.substring(2, 4) + ") " + digitos.substring(4, 9) + "-" + digitos.substring(9);
    }

    private static String tlv(String id, String valor) {
        return id + String.format("%02d", valor.getBytes(StandardCharsets.UTF_8).length) + valor;
    }

    private static String limpar(String valor, int max) {
        String texto = Normalizer.normalize(valor == null ? "" : valor, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replaceAll("[^A-Za-z0-9 ]", "")
                .toUpperCase()
                .trim();
        return texto.length() > max ? texto.substring(0, max) : texto;
    }

    static int crc16(String texto) {
        int crc = 0xFFFF;
        for (byte b : texto.getBytes(StandardCharsets.UTF_8)) {
            crc ^= (b & 0xFF) << 8;
            for (int i = 0; i < 8; i++) {
                crc = (crc & 0x8000) != 0 ? (crc << 1) ^ 0x1021 : crc << 1;
                crc &= 0xFFFF;
            }
        }
        return crc;
    }
}
