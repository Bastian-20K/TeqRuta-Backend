package cl.teqruta.backend.exception;

import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;

@RestControllerAdvice
public class ApiExceptionHandler {
    @ExceptionHandler(LimiteLoginException.class)
    ResponseEntity<ProblemDetail> limiteLogin(LimiteLoginException error) {
        return ResponseEntity.status(error.status())
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .header(HttpHeaders.RETRY_AFTER, Long.toString(error.esperaSegundos()))
                .cacheControl(CacheControl.noStore())
                .body(ProblemDetail.forStatusAndDetail(error.status(), error.getMessage()));
    }

    @ExceptionHandler(ApiException.class)
    ProblemDetail api(ApiException error) {
        return ProblemDetail.forStatusAndDetail(error.status(), error.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ProblemDetail validacion(MethodArgumentNotValidException error) {
        var problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Campos inválidos");
        problem.setProperty("campos", error.getBindingResult().getFieldErrors().stream()
                .map(field -> field.getField()).distinct().sorted().toList());
        return problem;
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ProblemDetail json() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "JSON inválido");
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ProblemDetail limiteMultipart() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.valueOf(413), "Se excedió el límite de carga multipart");
    }

    @ExceptionHandler(MultipartException.class)
    ProblemDetail multipart() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Solicitud multipart inválida");
    }

    @ExceptionHandler({DataIntegrityViolationException.class, ConcurrencyFailureException.class})
    ProblemDetail conflicto() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "Conflicto al guardar el recurso");
    }
}
