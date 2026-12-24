package com.soundbridge.transfer;

import com.soundbridge.transfer.TransferDtos.CreateTransferRequest;
import com.soundbridge.transfer.TransferDtos.ResolveTrackRequest;
import com.soundbridge.transfer.TransferDtos.TrackLine;
import com.soundbridge.transfer.TransferDtos.TransferJobResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/transfers")
public class TransferJobController {

    private final TransferJobService service;

    public TransferJobController(TransferJobService service) {
        this.service = service;
    }

    /** Starts a transfer; it runs in the background, so poll GET /{id} for progress. */
    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public TransferJobResponse create(Authentication auth, @Valid @RequestBody CreateTransferRequest request) {
        return service.create(auth.getName(), request);
    }

    @GetMapping
    public List<TransferJobResponse> list(Authentication auth) {
        return service.list(auth.getName());
    }

    @GetMapping("/{id}")
    public TransferJobResponse get(Authentication auth, @PathVariable UUID id) {
        return service.get(auth.getName(), id);
    }

    @GetMapping("/{id}/report")
    public TransferReport report(Authentication auth, @PathVariable UUID id) {
        return service.report(auth.getName(), id);
    }

    @PostMapping("/{id}/tracks/{trackId}/resolve")
    public TrackLine resolve(Authentication auth, @PathVariable UUID id, @PathVariable UUID trackId,
                             @RequestBody ResolveTrackRequest request) {
        return service.resolve(auth.getName(), id, trackId, request);
    }
}
