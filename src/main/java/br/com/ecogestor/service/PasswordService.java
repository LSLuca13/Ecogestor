package br.com.ecogestor.service;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public final class PasswordService {
    private static final int ITERACOES = 210000;
    private final SecureRandom aleatorio = new SecureRandom();

    public String gerarHash(char[] senha) {
        if (senha == null || senha.length < 8 || senha.length > 256)
            throw new IllegalArgumentException("A senha deve ter entre 8 e 256 caracteres.");
        byte[] salt = new byte[16];
        aleatorio.nextBytes(salt);
        return "pbkdf2-sha256$"
                + ITERACOES
                + "$"
                + Base64.getEncoder().encodeToString(salt)
                + "$"
                + Base64.getEncoder().encodeToString(calcular(senha, salt, ITERACOES));
    }

    public boolean verificar(char[] senha, String hashSalvo) {
        if (senha == null || senha.length > 256 || hashSalvo == null) return false;
        try {
            String[] partes = hashSalvo.split("\\$");
            if (partes.length != 4 || !partes[0].equals("pbkdf2-sha256")) return false;
            int iteracoes = Integer.parseInt(partes[1]);
            if (iteracoes < 100000 || iteracoes > 1000000) return false;
            byte[] salt = Base64.getDecoder().decode(partes[2]);
            byte[] esperado = Base64.getDecoder().decode(partes[3]);
            return MessageDigest.isEqual(esperado, calcular(senha, salt, iteracoes));
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private byte[] calcular(char[] senha, byte[] salt, int iteracoes) {
        PBEKeySpec especificacao = new PBEKeySpec(senha, salt, iteracoes, 256);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(especificacao)
                    .getEncoded();
        } catch (Exception e) {
            throw new IllegalStateException("Não foi possível proteger a senha.", e);
        } finally {
            especificacao.clearPassword();
        }
    }
}
