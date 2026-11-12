package br.com.gestao.condominio.core.security;

import br.com.gestao.condominio.identidade.domain.enums.Papel;

import java.util.List;
import java.util.UUID;

public record UsuarioAutenticado(UUID id, Papel papel) {
}