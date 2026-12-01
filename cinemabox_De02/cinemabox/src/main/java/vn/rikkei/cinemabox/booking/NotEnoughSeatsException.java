package vn.rikkei.cinemabox.booking;

/** Ném ra khi suất chiếu không còn đủ số ghế yêu cầu. */
public class NotEnoughSeatsException extends RuntimeException {

    public NotEnoughSeatsException(String message) {
        super(message);
    }
}

