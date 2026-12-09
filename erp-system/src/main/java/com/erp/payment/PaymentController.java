package com.erp.payment;

import java.math.BigDecimal;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {
	private final JdbcTemplate db;

	public PaymentController(JdbcTemplate db) {
		this.db = db;
	}

	@PostMapping
	@Transactional
	@PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','ACCOUNTANT')")
	public Map<String, Object> post(@RequestBody Payment p, Authentication auth) {
		if (p.amount() == null || p.amount().signum() <= 0)
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Payment amount must be positive");
		String party = Optional.ofNullable(p.partyType()).orElse("").toUpperCase(Locale.ROOT);
		if (!Set.of("SUPPLIER", "CUSTOMER").contains(party))
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "partyType must be SUPPLIER or CUSTOMER");
		String table = party.equals("SUPPLIER") ? "supplier" : "customer";
		if (db.queryForObject("select count(*) from " + table + " where id=?", Integer.class, p.partyId()) == 0)
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Party not found");
		String no = "PAY-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
		Long id = db.queryForObject(
				"insert into payment(payment_no,party_type,party_id,document_type,document_id,method,amount,reference,created_by) values(?,?,?,?,?,?,?,?,?) returning id",
				Long.class, no, party, p.partyId(), p.documentType(), p.documentId(), p.method(), p.amount(),
				p.reference(), auth.getName());
		return db.queryForMap("select * from payment where id=?", id);
	}

	@GetMapping
	public List<Map<String, Object>> list(@RequestParam(required = false) String partyType,
			@RequestParam(required = false) Long partyId) {
		return db.queryForList(
				"select * from payment where (? is null or party_type=?) and (? is null or party_id=?) order by paid_at desc limit 500",
				partyType, partyType, partyId, partyId);
	}

	public record Payment(String partyType, Long partyId, String documentType, Long documentId, String method,
			BigDecimal amount, String reference) {
	}
}
