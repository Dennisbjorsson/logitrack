package com.logitrack.servico_autenticacao.config;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.text.ParseException;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

@Configuration(proxyBeanMethods = false)
public class ChavesJwtConfig {

    private static final String NOME_ARQUIVO = "logitrack-rsa.jwk";

    @Bean
    public RSAKey chaveRsa(@Value("${logitrack.jwt.key-dir}") Path diretorio) {
        return carregarOuCriar(diretorio);
    }

    @Bean
    public JwtEncoder jwtEncoder(RSAKey chaveRsa) {
        return new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(chaveRsa)));
    }

    private static synchronized RSAKey carregarOuCriar(Path diretorio) {
        try {
            Files.createDirectories(diretorio);
            Path arquivo = diretorio.resolve(NOME_ARQUIVO);
            Path arquivoBloqueio = diretorio.resolve(NOME_ARQUIVO + ".lock");

            try (var canal = FileChannel.open(arquivoBloqueio, StandardOpenOption.CREATE,
                    StandardOpenOption.WRITE); var bloqueio = canal.lock()) {
                if (!Files.notExists(arquivo)) {
                    RSAKey chave = RSAKey.parse(Files.readString(arquivo));
                    if (!chave.isPrivate() || chave.size() < 2048
                            || !JWSAlgorithm.RS256.equals(chave.getAlgorithm())
                            || !KeyUse.SIGNATURE.equals(chave.getKeyUse())
                            || !chave.computeThumbprint().toString().equals(chave.getKeyID())) {
                        throw new IllegalStateException("A chave RSA armazenada é inválida.");
                    }
                    return chave;
                }

                RSAKey chave = new RSAKeyGenerator(2048)
                        .keyUse(KeyUse.SIGNATURE)
                        .algorithm(JWSAlgorithm.RS256)
                        .keyIDFromThumbprint(true)
                        .generate();
                gravarChave(diretorio, arquivo, chave);
                return chave;
            }
        } catch (IOException | ParseException | JOSEException exception) {
            throw new IllegalStateException("Não foi possível carregar ou persistir a chave RSA do serviço.");
        }
    }

    private static void gravarChave(Path diretorio, Path arquivo, RSAKey chave) throws IOException {
        Path temporario;
        if (Files.getFileStore(diretorio).supportsFileAttributeView("posix")) {
            var permissoes = PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------"));
            temporario = Files.createTempFile(diretorio, NOME_ARQUIVO, ".tmp", permissoes);
        } else {
            temporario = Files.createTempFile(diretorio, NOME_ARQUIVO, ".tmp");
        }
        try {
            Files.writeString(temporario, chave.toJSONString());
            Files.move(temporario, arquivo, StandardCopyOption.ATOMIC_MOVE);
        } finally {
            Files.deleteIfExists(temporario);
        }
    }
}
