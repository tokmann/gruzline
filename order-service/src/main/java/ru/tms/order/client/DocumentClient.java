package ru.tms.order.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import ru.tms.order.client.ClientDtos.CreateWaybillCommand;
import ru.tms.order.client.ClientDtos.DocumentRef;

/** Фасад служебного API Document Service. */
@FeignClient(name = "document", url = "${tms.services.document}")
public interface DocumentClient {

    @PostMapping("/internal/documents/waybills")
    DocumentRef createWaybill(@RequestBody CreateWaybillCommand command);
}
