package vn.rikkei.cinemabox.common;

/** Ném ra khi tham số yêu cầu không hợp lệ (ví dụ page âm, size ngoài phạm vi). */
public class BadRequestException extends RuntimeException {

    public BadRequestException(String message) {
        super(message);
    }
}
