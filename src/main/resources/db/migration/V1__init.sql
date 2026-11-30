CREATE TABLE inscripciones (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    evento_id BIGINT NOT NULL,
    estudiante_id BIGINT NOT NULL,
    fecha_inscripcion DATETIME NOT NULL,
    estado VARCHAR(20) NOT NULL,
    estatus INT NOT NULL DEFAULT 1              
);
CREATE INDEX idx_inscripciones_evento_estado ON inscripciones(evento_id, estado);