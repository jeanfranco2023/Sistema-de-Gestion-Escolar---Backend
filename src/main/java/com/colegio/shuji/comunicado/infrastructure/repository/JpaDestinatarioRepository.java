package com.colegio.shuji.comunicado.infrastructure.repository;

import com.colegio.shuji.comunicado.infrastructure.entity.ComunicadoDestinatarioEntity;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface JpaDestinatarioRepository
    extends JpaRepository<ComunicadoDestinatarioEntity, Long> {
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select e from ComunicadoDestinatarioEntity e where e.id = :id")
  Optional<ComunicadoDestinatarioEntity> bloquearPorId(@Param("id") Long id);

  @Query("select e from ComunicadoDestinatarioEntity e where e.comunicadoId = :valor order by e.id")
  List<ComunicadoDestinatarioEntity> buscarPorComunicadoId(@Param("valor") Long valor);

  @Query("select e from ComunicadoDestinatarioEntity e where e.apoderadoId = :valor order by e.id")
  List<ComunicadoDestinatarioEntity> buscarPorApoderadoId(@Param("valor") Long valor);

  @Modifying
  @Query("""
      insert into ComunicadoDestinatarioEntity (comunicadoId, apoderadoId, leido, acuseConfirmado)
      select :comunicadoId, a.id, false, false
      from ApoderadoEntity a
      where a.id in :apoderadoIds
      """)
  int insertarLoteParaApoderados(
      @Param("comunicadoId") Long comunicadoId,
      @Param("apoderadoIds") Collection<Long> apoderadoIds);
}
