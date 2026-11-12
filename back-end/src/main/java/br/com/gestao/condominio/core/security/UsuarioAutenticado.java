package br.com.gestao.condominio.core.security;

import java.util.List;
import java.util.UUID;

public record UsuarioAutenticado(UUID id, List<String> papeis) {
}