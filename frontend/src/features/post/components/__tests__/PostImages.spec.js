// @vitest-environment jsdom
import { describe, expect, it } from "vitest";
import { mount } from "@vue/test-utils";
import PostImages from "../PostImages.vue";
import { beforeEach, describe, it, expect } from "vitest";

// Danh sách ảnh mẫu dùng cho các test (kèm alt text).
const images = [
  { src: "https://cdn.devclimb.dev/a.png", alt: "A" },
  { src: "https://cdn.devclimb.dev/b.png", alt: "B" },
  { src: "https://cdn.devclimb.dev/c.png", alt: "C" },
  { src: "https://cdn.devclimb.dev/d.png", alt: "D" },
  { src: "https://cdn.devclimb.dev/e.png", alt: "E" },
];

// Helper mount component PostImages với props tùy chọn.
// Teleport (khung xem ảnh) được stub thành div đơn giản để không phụ thuộc DOM body thật.
function mountImages(overrides = {}) {
  return mount(PostImages, {
    props: { images: overrides.images ?? images },
    global: {
      stubs: {
        transition: false,
        "transition-group": false,
        Teleport: {
          template: "<div><slot /></div>",
        },
      },
    },
  });
}

// Thiết lập chung chạy trước các test: khởi tạo mock, dữ liệu và trạng thái để mỗi kịch bản bắt đầu ở điều kiện nhất quán.
beforeEach(() => {
  // Không cần clear mock vì component này không gọi API.
});

// Nhóm kiểm thử chung: chuẩn bị fixture/mocks cần thiết, thực thi từng kịch bản và đối chiếu kết quả bằng assertion.
describe("PostImages", () => {
  // Kiểm tra lớp CSS layout tùy theo số lượng ảnh: 1, 2, 3, nhiều.
  it("rendersize ảnh tùy số lượng: 1, 2, 3, nhiều", () => {
    const single = mountImages({ images: [images[0]] });
    expect(single.classes()).toContain("post-images--single");

    const two = mountImages({ images: images.slice(0, 2) });
    expect(two.classes()).toContain("post-images--two");

    const three = mountImages({ images: images.slice(0, 3) });
    expect(three.classes()).toContain("post-images--three");

    const many = mountImages();
    expect(many.classes()).toContain("post-images--many");
  });

  // Hiển thị tối đa 4 ảnh và ô "+N" khi có quá 4 ảnh.
  it("hiển thị tối đa 4 ảnh và ô +N", () => {
    const wrapper = mountImages();
    expect(wrapper.findAll(".post-images__cell")).toHaveLength(4);
    expect(wrapper.find(".post-images__cell--more").exists()).toBe(true);
    expect(wrapper.find(".post-images__more").text()).toBe("+1");
  });

  // Không hiển thị ô +N khi đúng 4 ảnh.
  it("không hiển thị ô +N khi đúng 4 ảnh", () => {
    const wrapper = mountImages({ images: images.slice(0, 4) });
    expect(wrapper.find(".post-images__cell--more").exists()).toBe(false);
  });

  // Chấp nhận cả chuỗi URL lẫn object {src, alt}.
  it("chấp nhận cả chuỗi URL lẫn object", () => {
    const wrapper = mountImages({
      images: [
        "https://cdn.devclimb.dev/str.png",
        { src: "https://cdn.devclimb.dev/obj.png", alt: "Obj" },
      ],
    });
    expect(wrapper.findAll("img")).toHaveLength(2);
    expect(wrapper.findAll("img")[0].attributes("src")).toBe(
      "https://cdn.devclimb.dev/str.png",
    );
    expect(wrapper.findAll("img")[1].attributes("alt")).toBe("Obj");
  });

  // Bấm ảnh mở khung xem và nhấn Esc đóng.
  it("bấm ảnh mở khung xem và nhấn Esc đóng", async () => {
    const wrapper = mountImages();
    wrapper.find(".post-images__cell").trigger("click");
    await wrapper.vm.$nextTick();

    const viewer = wrapper.find(".viewer");
    expect(viewer.exists()).toBe(true);
    expect(wrapper.find(".viewer__image").attributes("src")).toBe(
      images[0].src,
    );
    expect(wrapper.find(".viewer__count").text()).toBe("1 / 5");

    document.dispatchEvent(new KeyboardEvent("keydown", { key: "Escape" }));
    await wrapper.vm.$nextTick();
    expect(wrapper.find(".viewer").exists()).toBe(false);
  });

  // Mũi tên trái/phải chuyển ảnh trong khung xem.
  it("mũi tên chuyển ảnh trong khung xem", async () => {
    const wrapper = mountImages();
    wrapper.find(".post-images__cell").trigger("click");
    await wrapper.vm.$nextTick();

    document.dispatchEvent(new KeyboardEvent("keydown", { key: "ArrowRight" }));
    await wrapper.vm.$nextTick();
    expect(wrapper.find(".viewer__image").attributes("src")).toBe(
      images[1].src,
    );

    document.dispatchEvent(new KeyboardEvent("keydown", { key: "ArrowLeft" }));
    await wrapper.vm.$nextTick();
    expect(wrapper.find(".viewer__image").attributes("src")).toBe(
      images[0].src,
    );
  });

  // Bấm nút Close đóng khung xem.
  it("bấm nút Close đóng khung xem", async () => {
    const wrapper = mountImages();
    wrapper.find(".post-images__cell").trigger("click");
    await wrapper.vm.$nextTick();

    wrapper.find(".viewer__close").trigger("click");
    await wrapper.vm.$nextTick();
    expect(wrapper.find(".viewer").exists()).toBe(false);
  });

  // Không render gì khi mảng ảnh rỗng.
  it("không render gì khi mảng rỗng", () => {
    const wrapper = mountImages({ images: [] });
    expect(wrapper.find(".post-images").exists()).toBe(false);
  });

  // Lọc bỏ ảnh không có src (chuỗi rỗng, null).
  it("lọc bỏ ảnh không có src", () => {
    const wrapper = mountImages({
      images: [
        { src: "" },
        { url: "https://cdn.devclimb.dev/ok.png", alt: "Ok" },
        null,
      ],
    });
    expect(wrapper.findAll("img")).toHaveLength(1);
    expect(wrapper.find("img").attributes("src")).toBe(
      "https://cdn.devclimb.dev/ok.png",
    );
  });
});
