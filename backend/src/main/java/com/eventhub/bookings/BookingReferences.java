package com.eventhub.bookings;

import java.security.SecureRandom;

import org.springframework.stereotype.Component;

/** Референс брони: 8 символов алфавита Crockford, например {@code 7KQ3M9XD} (раздел 4). */
@Component
public class BookingReferences {

	/** Без I, L, O, U: их легко спутать с 1, 0 и V, когда референс диктуют или переписывают. */
	static final String ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ";

	static final int LENGTH = 8;

	private final SecureRandom random = new SecureRandom();

	private final BookingRepository bookings;

	public BookingReferences(BookingRepository bookings) {
		this.bookings = bookings;
	}

	/**
	 * Новый референс, которого ещё нет в базе; при совпадении генерируется другой (раздел 4).
	 * Две брони разных показов теоретически могут одновременно выбрать один референс из 32^8; тогда вторую
	 * остановит UNIQUE на {@code reference}, и покупателю достаточно повторить запрос.
	 */
	public String next() {
		String reference;
		do {
			reference = random();
		}
		while (bookings.existsByReference(reference));
		return reference;
	}

	private String random() {
		StringBuilder reference = new StringBuilder(LENGTH);
		for (int i = 0; i < LENGTH; i++) {
			reference.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
		}
		return reference.toString();
	}

}
