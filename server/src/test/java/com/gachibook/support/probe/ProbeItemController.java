package com.gachibook.support.probe;

import com.gachibook.common.paging.CursorResponse;
import com.gachibook.common.paging.PageQuery;
import com.gachibook.common.paging.PageResponse;
import com.gachibook.common.response.ApiResult;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 동시 수정과 목록을 확인하는 시험용 API */
@TestComponent
@RestController
@RequestMapping("/api/probe/items")
public class ProbeItemController {

    private final ProbeItemService service;

    public ProbeItemController(ProbeItemService service) {
        this.service = service;
    }

    public record Edit(long version, String title) {
    }

    @GetMapping
    ApiResult<PageResponse<String>> adminList(PageQuery query) {
        return ApiResult.ok(service.adminList(query));
    }

    @GetMapping("/guest")
    ApiResult<CursorResponse<String>> guestList(@RequestParam(required = false) Long cursor) {
        return ApiResult.ok(service.guestList(cursor));
    }

    @PutMapping("/{id}")
    ApiResult<Void> edit(@PathVariable long id, @RequestBody Edit edit) {
        service.edit(id, edit.version(), edit.title());
        return ApiResult.ok();
    }

    @PutMapping("/{id}/overlapped")
    ApiResult<Void> editOverlapped(@PathVariable long id, @RequestParam boolean flush, @RequestBody Edit edit) {
        service.editOverlapped(id, edit.version(), edit.title(), flush);
        return ApiResult.ok();
    }

    @PostMapping("/{id}/approve")
    ApiResult<Void> approve(@PathVariable long id) {
        service.approve(id);
        return ApiResult.ok();
    }

    @DeleteMapping("/{id}")
    ApiResult<Void> delete(@PathVariable long id) {
        service.delete(id);
        return ApiResult.ok();
    }
}
