package com.hmall.item.es;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.json.JSON;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.hmall.item.domain.po.Item;
import com.hmall.item.domain.po.ItemDoc;
import com.hmall.item.service.IItemService;
import com.hmall.item.service.impl.ItemServiceImpl;
import com.rabbitmq.client.AMQP;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.http.HttpHost;
import org.elasticsearch.action.bulk.BulkRequest;
import org.elasticsearch.action.get.GetRequest;
import org.elasticsearch.action.get.GetResponse;
import org.elasticsearch.action.index.IndexRequest;
import org.elasticsearch.action.search.SearchRequest;
import org.elasticsearch.action.search.SearchResponse;
import org.elasticsearch.action.update.UpdateRequest;
import org.elasticsearch.client.Request;
import org.elasticsearch.client.RequestOptions;
import org.elasticsearch.client.RestClient;
import org.elasticsearch.client.RestHighLevelClient;
import org.elasticsearch.client.indices.CreateIndexRequest;
import org.elasticsearch.client.indices.GetIndexRequest;
import org.elasticsearch.client.indices.GetIndexResponse;
import org.elasticsearch.common.xcontent.XContentType;
import org.elasticsearch.index.query.BoolQueryBuilder;
import org.elasticsearch.index.query.QueryBuilder;
import org.elasticsearch.index.query.QueryBuilders;
import org.elasticsearch.search.SearchHit;
import org.elasticsearch.search.SearchHits;
import org.elasticsearch.search.builder.SearchSourceBuilder;
import org.elasticsearch.search.fetch.subphase.highlight.HighlightBuilder;
import org.elasticsearch.search.fetch.subphase.highlight.HighlightField;
import org.elasticsearch.search.sort.SortOrder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Slf4j
@SpringBootTest
public class ElasticSearchTest {
    private RestHighLevelClient client;

    @Test
    void search() throws IOException {
        // 创建request对象
        SearchRequest request = new SearchRequest("items");
        // 配置request参数
        request.source()
                .query(QueryBuilders.matchQuery("name","脱脂牛奶"));
        // 发送request请求
        SearchResponse search = client.search(request, RequestOptions.DEFAULT);
        SearchHits hits = search.getHits();
        long total = hits.getTotalHits().value;
        SearchHit[] hit=hits.getHits();
        for(SearchHit h:hit){
            String json=h.getSourceAsString();
            System.out.println(json);
        }
    }
    @Autowired
    private  IItemService itemService;
    @BeforeEach
    void init(){
        client = new RestHighLevelClient(RestClient.builder(
                HttpHost.create("http://192.168.42.131:9200")
        ));
    }
    @AfterEach
    void close() throws IOException {
        if(client!=null){
            client.close();
        }
    }

    @Test
    void test() throws IOException {
        String json="{\n" +
                "  \"mappings\": {\n" +
                "    \"properties\": {\n" +
                "      \"id\":{\n" +
                "        \"type\": \"keyword\"\n" +
                "      },\n" +
                "      \"name\":{\n" +
                "        \"type\":\"text\",\n" +
                "         \"analyzer\": \"ik_smart\"\n" +
                "      },\n" +
                "      \"price\":{\n" +
                "        \"type\": \"integer\"\n" +
                "      },\n" +
                "      \"image\":{\n" +
                "        \"type\": \"keyword\",\n" +
                "        \"index\": false\n" +
                "      },\n" +
                "      \"category\":{\n" +
                "        \"type\": \"keyword\"\n" +
                "      },\n" +
                "      \"brand\":{\n" +
                "        \"type\": \"keyword\"\n" +
                "      },\n" +
                "      \"sold\":{\n" +
                "        \"type\": \"integer\"\n" +
                "      },\n" +
                "      \"commentCount\":{\n" +
                "        \"type\": \"integer\",\n" +
                "        \"index\": false\n" +
                "      },\n" +
                "      \"isAD\":{\n" +
                "        \"type\": \"boolean\"\n" +
                "      },\n" +
                "      \"updateTime\":{\n" +
                "        \"type\": \"date\"\n" +
                "      }\n" +
                "    }\n" +
                "  }\n" +
                "}";
        System.out.println(client);
        CreateIndexRequest request = new CreateIndexRequest("items");
        request.source(json, XContentType.JSON);
        client.indices().create(request, RequestOptions.DEFAULT);
    }
    @Test
    void get() throws IOException {
        GetIndexRequest request=new GetIndexRequest("items");
        GetIndexResponse response = client.indices().get(request, RequestOptions.DEFAULT);
        System.err.println(response.toString());
    }
    @Test
    void put() throws IOException {
        // 准备文档数据
        // 根据id查询数据库数据
        Item item=itemService.getById(100000011127L);
        // 将数据库数据转为文档数据
        ItemDoc doc= BeanUtil.copyProperties(item,ItemDoc.class);
        doc.setPrice(2000000000);
        // 将文档数据转为Json数据
        String jsonStr = JSONUtil.toJsonStr(doc);
        // 创建索引库请求
        IndexRequest request=new IndexRequest("items").id(doc.getId());
        // 准备请求参数
        request.source(jsonStr, XContentType.JSON);
        // 使用客户端发出请求
        client.index(request,RequestOptions.DEFAULT);
    }
    @Test
    void test123() throws IOException {
        GetRequest getRequest=new GetRequest("items","100000011127");
        GetResponse response=client.get(getRequest,RequestOptions.DEFAULT);
        String json=response.getSourceAsString();
        ItemDoc bean = JSONUtil.toBean(json, ItemDoc.class);
        System.out.println(bean.toString());
    }
    @Test
    void test2() throws IOException {
        int page=1;
        // 准备数据源
        while (true) {
            // 分页查询数据库
            int pageSize=1000;
            Page<Item> pages=itemService.lambdaQuery()
                    .eq(Item::getStatus,1)
                    .page(Page.of(page,pageSize));
            List<Item> records = pages.getRecords();
            if(records==null||records.isEmpty()){
                break;
            }
            // 准备批量查询的请求
            BulkRequest request=new BulkRequest();
            for(Item item:records){
                ItemDoc itemDoc = BeanUtil.copyProperties(item, ItemDoc.class);
                String jsonStr = JSONUtil.toJsonStr(itemDoc);
                request.add(new IndexRequest("items").id(itemDoc.getId()).source(jsonStr, XContentType.JSON));
            }
            client.bulk(request,RequestOptions.DEFAULT);
            page=page+1;
        }
    }
    @Test
    void test4() throws IOException {
        IndexRequest request=new IndexRequest("items").id("1");
        Item item=itemService.getById(100000011127L);
        ItemDoc itemDoc = BeanUtil.copyProperties(item,ItemDoc.class);
        String jsonStr = JSONUtil.toJsonStr(itemDoc);
        request.source(jsonStr, XContentType.JSON);
        client.index(request,RequestOptions.DEFAULT);
    }
    @Test
    void test3() throws IOException {
        // 创建请求对象
        SearchRequest request=new SearchRequest("items");
        // 创建请求参数
        BoolQueryBuilder boolQueryBuilder=QueryBuilders.boolQuery();
        boolQueryBuilder.must(QueryBuilders.matchQuery("name","脱脂牛奶"));
        boolQueryBuilder.must(QueryBuilders.termQuery("brand","德亚"));
        boolQueryBuilder.filter(QueryBuilders.rangeQuery("price").lte(30000));
        request.source().query(boolQueryBuilder);
        // 发出请求
        SearchResponse search = client.search(request, RequestOptions.DEFAULT);
        System.err.println(Objects.requireNonNull(search.getHits().getTotalHits()).value);
        search.getHits().forEach(e->{
            System.out.println(e.getSourceAsString());
        });
    }
    @Test
    void get123() throws IOException {
        // 设置分页数据
        int pageNo=2,pageSize=50;
        // 创建请求对象
        SearchRequest request=new SearchRequest("items");
        // 设置请求参数
        // 查询范围
        request.source().query(QueryBuilders.matchAllQuery());
        // 分页参数
        request.source().from((pageNo-1)*pageSize).size(pageSize);
        // 排序方式
        request.source().sort("sold", SortOrder.DESC).sort("price", SortOrder.ASC);
        // 发出请求
        SearchResponse search = client.search(request, RequestOptions.DEFAULT);
        search.getHits().forEach(e->{
            System.out.println(e.getSourceAsString());
        });
    }
    @Test
    void testament() throws IOException {
        // 创建请求对象
        SearchRequest request=new SearchRequest("items");
        // 设置请求参数
        request.source()
                .highlighter(SearchSourceBuilder.highlight().field("name"))
                .query(QueryBuilders.matchQuery("name","脱脂牛奶"));
        SearchResponse search = client.search(request, RequestOptions.DEFAULT);
        SearchHits hits = search.getHits();
        for (SearchHit hit : hits) {
            // 获取source结果
            String sourceAsString = hit.getSourceAsString();
            // 反序列化成Java对象
            ItemDoc bean = JSONUtil.toBean(JSONUtil.toJsonStr(sourceAsString), ItemDoc.class);
            // 处理高亮结果
            Map<String, HighlightField> highlightFields = hit.getHighlightFields();
            if(highlightFields!=null||!highlightFields.isEmpty()){
                // 根据高亮字段名获取高亮结果
                HighlightField nameField = highlightFields.get("name");
                // 覆盖非高亮结果
                String string = nameField.getFragments()[0].string();
                bean.setName(string);
            }
            System.out.println(bean.toString());
        }
    }

    @Test
    void test1() throws IOException {
//        GetRequest getRequest=new GetRequest("items","546872");
//        GetResponse response = client.get(getRequest, RequestOptions.DEFAULT);
//        String sourceAsString = response.getSourceAsString();
//        System.out.println(sourceAsString);

        // 1.根据id查询商品数据
        Item item = itemService.getById(546872L);
        // 2.转换为文档类型
        ItemDoc itemDoc = BeanUtil.copyProperties(item, ItemDoc.class);
        // 3.将ItemDTO转json
        String doc = JSONUtil.toJsonStr(itemDoc);
//        IndexRequest request=new IndexRequest("items").id("1");
//        request.source(doc,XContentType.JSON);
//        client.index(request,RequestOptions.DEFAULT);

//        UpdateRequest request=new UpdateRequest("items","546872");
//        // 准备请求参数
//        request.doc(
//                "name","苹果17promax"
//        );
//        client.update(request,RequestOptions.DEFAULT);

        // 批量操作
        BulkRequest request=new BulkRequest();
        request.add(new IndexRequest("items").id("1").source(doc, XContentType.JSON));
        client.bulk(request,RequestOptions.DEFAULT);
    }
    @Test
    void ajdksh() throws IOException {
        SearchRequest request=new SearchRequest("items");
        request.source().query(QueryBuilders.boolQuery().must(QueryBuilders.matchQuery("brand","华为")))
                .size(100);
        SearchResponse search = client.search(request, RequestOptions.DEFAULT);
        SearchHits hits = search.getHits();
        for (SearchHit hit : hits) {
            String sourceAsString = hit.getSourceAsString();
            System.out.println(sourceAsString+"\n");
        }
    }


}
