package com.clouddesk.task;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
class TaskExceptionHandler {

    @ExceptionHandler(TaskNotFoundException.class)
    ResponseEntity<ProblemDetail> notFound(TaskNotFoundException exception) {
        return problem(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    @ExceptionHandler(TaskCommentNotFoundException.class)
    ResponseEntity<ProblemDetail> commentNotFound(TaskCommentNotFoundException exception) {
        return problem(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    @ExceptionHandler(InvalidTaskAssigneeException.class)
    ResponseEntity<ProblemDetail> invalidAssignee(InvalidTaskAssigneeException exception) {
        return problem(HttpStatus.BAD_REQUEST, exception.getMessage());
    }

    @ExceptionHandler(InvalidTaskPageException.class)
    ResponseEntity<ProblemDetail> invalidPage(InvalidTaskPageException exception) {
        return problem(HttpStatus.BAD_REQUEST, exception.getMessage());
    }

    @ExceptionHandler(ArchivedProjectTaskException.class)
    ResponseEntity<ProblemDetail> archivedProject(ArchivedProjectTaskException exception) {
        return problem(HttpStatus.CONFLICT, exception.getMessage());
    }

    @ExceptionHandler({StaleTaskVersionException.class, ObjectOptimisticLockingFailureException.class})
    ResponseEntity<ProblemDetail> staleVersion(RuntimeException exception) {
        String detail = exception instanceof StaleTaskVersionException
                ? exception.getMessage()
                : "Task was changed by another request; reload it and try again";
        return problem(HttpStatus.CONFLICT, detail);
    }

    private ResponseEntity<ProblemDetail> problem(HttpStatus status, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        return ResponseEntity.status(status).body(problem);
    }
}
