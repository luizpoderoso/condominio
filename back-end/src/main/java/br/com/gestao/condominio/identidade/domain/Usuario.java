package br.com.gestao.condominio.identidade.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import java.util.UUID;

@Entity
public class Usuario {
    @Id
    private UUID id;
    }