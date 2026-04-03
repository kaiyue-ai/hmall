package com.hmall.search.controller;

public class SearchController {
    @ApiOperation("搜索商品")
    @GetMapping("/list")
    public PageDTO<ItemDTO> search(ItemPageQuery query) {
        // 分页查询
        
        // 封装并返回
        return PageDTO.of(result, ItemDTO.class);
    }
}
