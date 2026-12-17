package com.pessoal.galeria_ney.infra.config;

import com.pessoal.galeria_ney.domain.UserRole;
import com.pessoal.galeria_ney.domain.Usuario;
import com.pessoal.galeria_ney.repository.UsuarioRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class AdminUserSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminUserSeeder.class);

    private final UsuarioRepository repository;
    private final PasswordEncoder passwordEncoder;
    private final String loginAdmin;
    private final String senhaAdmin;

    public AdminUserSeeder(UsuarioRepository repository,
                           PasswordEncoder passwordEncoder,
                           @Value("${api.admin.login}") String loginAdmin,
                           @Value("${api.admin.password}") String senhaAdmin) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
        this.loginAdmin = loginAdmin;
        this.senhaAdmin = senhaAdmin;
    }

    @Override
    public void run(String... args) {
        if (repository.findByLogin(loginAdmin) != null) {
            log.info("Usuário ADMIN já existe no banco de dados.");
            return;
        }
        if (senhaAdmin == null || senhaAdmin.length() < 8) {
            log.warn("ADMIN_PASSWORD não definida (mínimo 8 caracteres): administrador inicial NÃO foi criado.");
            return;
        }

        Usuario admin = new Usuario();
        admin.setLogin(loginAdmin);
        admin.setSenha(passwordEncoder.encode(senhaAdmin));
        admin.setRole(UserRole.ADMIN);
        admin.setDescricao("Criador e Administrador Principal da Plataforma.");
        repository.save(admin);

        log.info("Usuário ADMIN inicial criado com sucesso.");
    }
}
