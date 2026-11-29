package com.colegio.shuji.convivencia.infrastructure.entity;

import com.colegio.shuji.convivencia.domain.enums.EstadoIncidencia;
import com.colegio.shuji.convivencia.domain.enums.TipoFalta;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(name = "v_incidencias_convivencia_detalle")
@Getter
@NoArgsConstructor
public class VistaIncidenciaDetalleEntity {
  @Id
  @Column(name = "incidencia_id", nullable = false)
  private Long id;

  @Column(name = "matricula_id", nullable = false)
  private Long matriculaId;

  @Column(name = "fecha_incidencia", nullable = false)
  private LocalDate fechaIncidencia;

  @Enumerated(EnumType.STRING)
  @Column(name = "tipo_falta", nullable = false, length = 20)
  private TipoFalta tipoFalta;

  @Column(name = "descripcion", nullable = false, columnDefinition = "text")
  private String descripcion;

  @Column(name = "reportado_por_usuario_id", nullable = false)
  private Long reportadoPorUsuarioId;

  @Column(name = "requiere_citacion", nullable = false)
  private Boolean requiereCitacion;

  @Enumerated(EnumType.STRING)
  @Column(name = "estado", nullable = false, length = 20)
  private EstadoIncidencia estado;

  @Column(name = "fecha_creacion", nullable = false)
  private OffsetDateTime fechaCreacion;

  @Column(name = "anio_lectivo_id", nullable = false)
  private Short anioLectivoId;

  @Column(name = "anio", nullable = false)
  private Short anio;

  @Column(name = "nivel_id")
  private Short nivelId;

  @Column(name = "nivel_nombre", length = 30)
  private String nivelNombre;

  @Column(name = "grado_id")
  private Short gradoId;

  @Column(name = "grado_nombre", length = 30)
  private String gradoNombre;

  @Column(name = "seccion_id")
  private Integer seccionId;

  @Column(name = "seccion_letra", length = 1)
  private String seccionLetra;

  @Column(name = "nombre_estudiante", length = 100)
  private String nombreEstudiante;
}
