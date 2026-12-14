package ermiao.travelserver.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 统一分页响应：page / size / total / pages / records。
 */
@Schema(description = "分页响应")
@Data
public class PageResponse<T> {

    @Schema(description = "当前页，从 1 开始")
    private long page;

    @Schema(description = "每页条数")
    private long size;

    @Schema(description = "总记录数")
    private long total;

    @Schema(description = "总页数")
    private long pages;

    @Schema(description = "当前页数据")
    private List<T> records;

    public static <T> PageResponse<T> of(long page, long size, long total, List<T> records) {
        PageResponse<T> response = new PageResponse<>();
        response.setPage(page);
        response.setSize(size);
        response.setTotal(total);
        response.setPages(size > 0 ? (total + size - 1) / size : 0);
        response.setRecords(records);
        return response;
    }
}
