package com.colegio.shuji.usuario.infrastructure.adapter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.colegio.shuji.shared.application.port.out.AuditContextPort;
import com.colegio.shuji.usuario.domain.model.Usuario;
import com.colegio.shuji.usuario.infrastructure.entity.UsuarioEntity;
import com.colegio.shuji.usuario.infrastructure.repository.JpaUsuarioRepository;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class UserRepositoryAdapterBusquedaTest {

  private JpaUsuarioRepository jpa;
  private UserPersistenceMapper mapper;
  private UserRepositoryAdapter adapter;

  @BeforeEach
  void setUp() {
    jpa = mock(JpaUsuarioRepository.class);
    mapper = mock(UserPersistenceMapper.class);
    adapter = new UserRepositoryAdapter(mock(AuditContextPort.class), jpa, mapper);
  }

  @Test
  void colisionUsernameCorreoNoLanzaExcepcionYPrefiereElCorreo() {
    UsuarioEntity porCorreo = mock(UsuarioEntity.class);
    Usuario dominio = mock(Usuario.class);
    when(jpa.findByEmail("x@shuji.edu.pe")).thenReturn(Optional.of(porCorreo));
    when(mapper.toDomain(porCorreo)).thenReturn(dominio);

    Optional<Usuario> r = adapter.findByUsernameOrEmail("x@shuji.edu.pe");

    assertTrue(r.isPresent());
    assertEquals(dominio, r.get());
    verify(jpa, never()).findByUsername("x@shuji.edu.pe");
    verify(jpa, never()).findByUsernameOrEmail("x@shuji.edu.pe");
  }

  @Test
  void sinCorreoCoincidenteBuscaPorNombreDeUsuario() {
    UsuarioEntity porUsuario = mock(UsuarioEntity.class);
    Usuario dominio = mock(Usuario.class);
    when(jpa.findByEmail("docente1")).thenReturn(Optional.empty());
    when(jpa.findByUsername("docente1")).thenReturn(Optional.of(porUsuario));
    when(mapper.toDomain(porUsuario)).thenReturn(dominio);

    assertEquals(dominio, adapter.findByUsernameOrEmail("docente1").orElseThrow());
  }

  @Test
  void sinCoincidenciasDevuelveVacio() {
    when(jpa.findByEmail("nadie")).thenReturn(Optional.empty());
    when(jpa.findByUsername("nadie")).thenReturn(Optional.empty());

    assertTrue(adapter.findByUsernameOrEmail("nadie").isEmpty());
  }
}
