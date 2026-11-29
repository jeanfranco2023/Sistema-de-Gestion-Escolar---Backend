package com.colegio.shuji.curriculo.infrastructure.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(name = "v_asignaciones_docente_detalle")
@Getter
@NoArgsConstructor
public class VistaAsignacionDocenteDetalleEntity {
  @Id
  @Column(name = "asignacion_id", nullable = false)
  private Long id;

  @Column(name = "anio_lectivo_id", nullable = false)
  private Short anioLectivoId;

  @Column(name = "anio", nullable = false)
  private Short anio;

  @Column(name = "nivel_id", nullable = false)
  private Short nivelId;

  @Column(name = "codigo_nivel", nullable = false, length = 20)
  private String codigoNivel;

  @Column(name = "nivel_nombre", nullable = false, length = 30)
  private String nivelNombre;

  @Column(name = "grado_id", nullable = false)
  private Short gradoId;

  @Column(name = "numero_grado", nullable = false)
  private Short numeroGrado;

  @Column(name = "grado_nombre", nullable = false, length = 30)
  private String gradoNombre;

  @Column(name = "seccion_id", nullable = false)
  private Integer seccionId;

  @Column(name = "seccion_letra", nullable = false, length = 1)
  private String seccionLetra;

  @Column(name = "aula_codigo", length = 30)
  private String aulaCodigo;

  @Column(name = "area_curricular_id", nullable = false)
  private Short areaCurricularId;

  @Column(name = "area_nombre", nullable = false, length = 60)
  private String areaNombre;

  @Column(name = "docente_usuario_id", nullable = false)
  private Long docenteUsuarioId;

  @Column(name = "docente_nombre", length = 200)
  private String docenteNombre;
}
