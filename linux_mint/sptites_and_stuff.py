#!/usr/bin/env python3
"""
Sptites & Stuff - Linux Mint Edition
A fast, elegant sprite sheet converter, cutter, grid snapping tool, background remover,
and GIF animator designed natively for Linux Mint (Cinnamon, MATE, XFCE).

Requirements:
    sudo apt install python3-tk python3-pil python3-pil.imagetk
Run:
    python3 sptites_and_stuff.py
"""

import os
import sys
import math
import zipfile
import tkinter as tk
from tkinter import ttk, filedialog, messagebox, colorchooser
from PIL import Image, ImageTk, ImageDraw, ImageSequence

class SptitesAndStuffLinux:
    def __init__(self, root):
        self.root = root
        self.root.title("Sptites & Stuff - Linux Mint Edition")
        self.root.geometry("1180x780")
        self.root.minsize(800, 600)
        self.root.configure(bg="#1e1e2e")

        # Application State
        self.source_image = None
        self.current_image = None  # PIL Image
        self.tk_image = None
        self.image_filename = "untitled"
        self.zoom_level = 1.0
        self.pan_x = 0
        self.pan_y = 0

        # Snapping & Grid Config
        self.grid_enabled = tk.BooleanVar(value=True)
        self.snap_enabled = tk.BooleanVar(value=True)
        self.cell_size = tk.IntVar(value=32)
        self.snap_tolerance = 14

        # Cutter Mode: "pencil", "lasso", "pan"
        self.cut_mode = tk.StringVar(value="pencil")
        self.cut_points = []
        self.extracted_sprites = []  # list of PIL Images

        # Drag state
        self.drag_start_x = 0
        self.drag_start_y = 0

        self.setup_ui()
        self.load_default_sample()

    def setup_ui(self):
        style = ttk.Style()
        style.theme_use("clam")
        style.configure("TFrame", background="#181825")
        style.configure("TLabel", background="#181825", foreground="#cdd6f4", font=("Sans", 10))
        style.configure("TButton", background="#313244", foreground="#cdd6f4", font=("Sans", 10, "bold"), borderwidth=0)
        style.map("TButton", background=[("active", "#45475a")])

        # Top Control Bar
        top_bar = tk.Frame(self.root, bg="#11111b", height=50, padx=10, pady=8)
        top_bar.pack(side=tk.TOP, fill=tk.X)

        btn_open = tk.Button(top_bar, text="📂 Open Image / GIF", bg="#89b4fa", fg="#11111b",
                             font=("Sans", 10, "bold"), relief=tk.FLAT, padx=12, command=self.open_image)
        btn_open.pack(side=tk.LEFT, padx=4)

        btn_split_gif = tk.Button(top_bar, text="🎞 Break Down GIF", bg="#fab387", fg="#11111b",
                                  font=("Sans", 10, "bold"), relief=tk.FLAT, padx=10, command=self.break_down_gif)
        btn_split_gif.pack(side=tk.LEFT, padx=4)

        btn_remove_bg = tk.Button(top_bar, text="✨ Auto Remove BG", bg="#a6e3a1", fg="#11111b",
                                  font=("Sans", 10, "bold"), relief=tk.FLAT, padx=10, command=self.remove_background)
        btn_remove_bg.pack(side=tk.LEFT, padx=4)

        # Mode Selection
        lbl_mode = tk.Label(top_bar, text="Mode:", bg="#11111b", fg="#bac2de")
        lbl_mode.pack(side=tk.LEFT, padx=(14, 2))

        modes = [("✏ Pencil Line Slicer", "pencil"), ("⭕ Freehand Lasso", "lasso"), ("✋ Pan / Move", "pan")]
        for text, val in modes:
            rb = tk.Radiobutton(top_bar, text=text, value=val, variable=self.cut_mode,
                                bg="#11111b", fg="#cdd6f4", selectcolor="#313244",
                                activebackground="#11111b", activeforeground="#89dceb")
            rb.pack(side=tk.LEFT, padx=4)

        # Grid and Snapping Controls
        chk_grid = tk.Checkbutton(top_bar, text="Grid", variable=self.grid_enabled,
                                  bg="#11111b", fg="#cdd6f4", selectcolor="#313244", command=self.redraw_canvas)
        chk_grid.pack(side=tk.LEFT, padx=(12, 2))

        chk_snap = tk.Checkbutton(top_bar, text="Snap to Grid", variable=self.snap_enabled,
                                  bg="#11111b", fg="#cdd6f4", selectcolor="#313244")
        chk_snap.pack(side=tk.LEFT, padx=2)

        lbl_grid = tk.Label(top_bar, text="Cell:", bg="#11111b", fg="#bac2de")
        lbl_grid.pack(side=tk.LEFT, padx=(6, 2))

        cb_cell = ttk.Combobox(top_bar, textvariable=self.cell_size, values=[16, 24, 32, 48, 64, 128], width=4)
        cb_cell.pack(side=tk.LEFT, padx=2)
        cb_cell.bind("<<ComboboxSelected>>", lambda e: self.redraw_canvas())

        # Zoom Controls
        btn_zoom_in = tk.Button(top_bar, text="➕", bg="#313244", fg="#cdd6f4", relief=tk.FLAT, command=self.zoom_in)
        btn_zoom_in.pack(side=tk.RIGHT, padx=2)
        btn_zoom_out = tk.Button(top_bar, text="➖", bg="#313244", fg="#cdd6f4", relief=tk.FLAT, command=self.zoom_out)
        btn_zoom_out.pack(side=tk.RIGHT, padx=2)
        btn_zoom_reset = tk.Button(top_bar, text="100%", bg="#313244", fg="#cdd6f4", relief=tk.FLAT, command=self.zoom_reset)
        btn_zoom_reset.pack(side=tk.RIGHT, padx=4)

        # Main Workspace (Split Canvas and Cuts Tray)
        workspace = tk.PanedWindow(self.root, orient=tk.VERTICAL, bg="#181825", sashwidth=4)
        workspace.pack(fill=tk.BOTH, expand=True)

        # Canvas Frame
        canvas_frame = tk.Frame(workspace, bg="#181825")
        self.canvas = tk.Canvas(canvas_frame, bg="#11111b", highlightthickness=0)
        self.canvas.pack(fill=tk.BOTH, expand=True)

        # Canvas Event Bindings
        self.canvas.bind("<ButtonPress-1>", self.on_mouse_down)
        self.canvas.bind("<B1-Motion>", self.on_mouse_drag)
        self.canvas.bind("<ButtonRelease-1>", self.on_mouse_up)
        self.canvas.bind("<MouseWheel>", self.on_mouse_wheel)  # Windows/mac
        self.canvas.bind("<Button-4>", lambda e: self.zoom_in())   # Linux scroll up
        self.canvas.bind("<Button-5>", lambda e: self.zoom_out())  # Linux scroll down

        workspace.add(canvas_frame, minsize=400)

        # Bottom Cuts Tray
        bottom_tray = tk.Frame(workspace, bg="#181825", height=160, padx=12, pady=8)
        lbl_tray = tk.Label(bottom_tray, text="Extracted PNG Sprites", font=("Sans", 11, "bold"), bg="#181825", fg="#cdd6f4")
        lbl_tray.pack(anchor=tk.W)

        tray_controls = tk.Frame(bottom_tray, bg="#181825")
        tray_controls.pack(fill=tk.X, pady=4)

        self.btn_export_zip = tk.Button(tray_controls, text="📦 Export All to ZIP (PNG)", bg="#cba6f7", fg="#11111b",
                                        font=("Sans", 10, "bold"), relief=tk.FLAT, padx=10, command=self.export_all_zip)
        self.btn_export_zip.pack(side=tk.LEFT, padx=4)

        btn_create_gif = tk.Button(tray_controls, text="🎬 Create Animated GIF", bg="#f9e2af", fg="#11111b",
                                   font=("Sans", 10, "bold"), relief=tk.FLAT, padx=10, command=self.create_animated_gif)
        btn_create_gif.pack(side=tk.LEFT, padx=4)

        btn_clear = tk.Button(tray_controls, text="🗑 Clear Cuts", bg="#f38ba8", fg="#11111b",
                              font=("Sans", 10, "bold"), relief=tk.FLAT, padx=8, command=self.clear_cuts)
        btn_clear.pack(side=tk.LEFT, padx=4)

        # Cuts Scroll Area
        self.cuts_canvas = tk.Canvas(bottom_tray, bg="#11111b", height=80, highlightthickness=0)
        self.cuts_canvas.pack(fill=tk.X, expand=True)

        workspace.add(bottom_tray, minsize=140)

    def load_default_sample(self):
        # Create a 4-frame 128x32 pixel character sample
        img = Image.new("RGBA", (128, 32), (0, 0, 0, 0))
        draw = ImageDraw.Draw(img)
        colors = [(239, 68, 68), (59, 130, 246), (16, 185, 129), (245, 158, 11)]
        for f in range(4):
            ox = f * 32
            # Body
            draw.rectangle([ox + 8, 8, ox + 24, 24], fill=colors[f], outline=(255, 255, 255))
            # Head
            draw.ellipse([ox + 10, 2, ox + 22, 12], fill=(226, 232, 240))
            # Feet
            draw.rectangle([ox + 10, 24, ox + 14, 30], fill=(71, 85, 105))
            draw.rectangle([ox + 18, 24, ox + 22, 30], fill=(71, 85, 105))
        self.current_image = img
        self.image_filename = "knight_sample"
        self.zoom_level = 4.0
        self.redraw_canvas()

    def open_image(self):
        path = filedialog.askopenfilename(
            title="Open Image or Animated GIF",
            filetypes=[("Image Files", "*.png *.jpg *.jpeg *.gif *.webp *.bmp"), ("All Files", "*.*")]
        )
        if not path:
            return

        ext = os.path.splitext(path)[1].lower()
        if ext == ".gif":
            self.break_down_gif(path)
            return

        try:
            self.current_image = Image.open(path).convert("RGBA")
            self.image_filename = os.path.splitext(os.path.basename(path))[0]
            self.zoom_level = 2.0
            self.pan_x = 0
            self.pan_y = 0
            self.redraw_canvas()
        except Exception as e:
            messagebox.showerror("Error", f"Failed to open image:\n{e}")

    def break_down_gif(self, path=None):
        if not path:
            path = filedialog.askopenfilename(
                title="Select Animated GIF to Break Down",
                filetypes=[("GIF Files", "*.gif")]
            )
        if not path:
            return

        try:
            im = Image.open(path)
            frames = []
            for frame in ImageSequence.Iterator(im):
                frames.append(frame.convert("RGBA"))

            self.extracted_sprites.extend(frames)
            self.current_image = frames[0]
            self.image_filename = os.path.splitext(os.path.basename(path))[0]
            self.redraw_canvas()
            self.redraw_cuts_tray()
            messagebox.showinfo("GIF Broken Down", f"Extracted {len(frames)} PNG frames from GIF!")
        except Exception as e:
            messagebox.showerror("Error", f"Failed to break down GIF:\n{e}")

    def remove_background(self):
        if not self.current_image:
            return
        img = self.current_image.copy()
        width, height = img.size
        # Sample top-left corner color
        bg_color = img.getpixel((0, 0))
        # Flood fill transparency from (0,0)
        ImageDraw.floodfill(img, (0, 0), (0, 0, 0, 0), thresh=25)
        ImageDraw.floodfill(img, (width - 1, 0), (0, 0, 0, 0), thresh=25)
        ImageDraw.floodfill(img, (0, height - 1), (0, 0, 0, 0), thresh=25)
        ImageDraw.floodfill(img, (width - 1, height - 1), (0, 0, 0, 0), thresh=25)
        self.current_image = img
        self.redraw_canvas()
        messagebox.showinfo("Background Removed", "Outer background removed with transparent alpha channel!")

    def on_mouse_down(self, event):
        if self.cut_mode.get() == "pan":
            self.drag_start_x = event.x
            self.drag_start_y = event.y
        else:
            img_pt = self.screen_to_image(event.x, event.y)
            if self.snap_enabled.get():
                img_pt = self.snap_point(img_pt)
            self.cut_points = [img_pt]

    def on_mouse_drag(self, event):
        if self.cut_mode.get() == "pan":
            dx = event.x - self.drag_start_x
            dy = event.y - self.drag_start_y
            self.pan_x += dx
            self.pan_y += dy
            self.drag_start_x = event.x
            self.drag_start_y = event.y
            self.redraw_canvas()
        else:
            img_pt = self.screen_to_image(event.x, event.y)
            if self.snap_enabled.get():
                img_pt = self.snap_point(img_pt)
            self.cut_points.append(img_pt)
            self.redraw_canvas()

    def on_mouse_up(self, event):
        if self.cut_mode.get() != "pan" and len(self.cut_points) >= 2:
            self.commit_cut()
            self.cut_points = []
            self.redraw_canvas()

    def snap_point(self, pt):
        c = self.cell_size.get()
        if c <= 0: return pt
        x, y = pt
        near_x = round(x / c) * c
        near_y = round(y / c) * c
        snap_x = near_x if abs(x - near_x) <= self.snap_tolerance else x
        snap_y = near_y if abs(y - near_y) <= self.snap_tolerance else y
        return (snap_x, snap_y)

    def commit_cut(self):
        if not self.current_image or len(self.cut_points) < 2:
            return

        xs = [p[0] for p in self.cut_points]
        ys = [p[1] for p in self.cut_points]
        min_x, max_x = max(0, int(min(xs))), min(self.current_image.width, int(max(xs)) + 1)
        min_y, max_y = max(0, int(min(ys))), min(self.current_image.height, int(max(ys)) + 1)

        w = max_x - min_x
        h = max_y - min_y
        if w <= 0 or h <= 0:
            return

        if self.cut_mode.get() == "lasso" and len(self.cut_points) >= 3:
            # Cut with alpha mask
            mask = Image.new("L", (w, h), 0)
            draw = ImageDraw.Draw(mask)
            shifted = [(p[0] - min_x, p[1] - min_y) for p in self.cut_points]
            draw.polygon(shifted, fill=255)

            cropped = self.current_image.crop((min_x, min_y, max_x, max_y))
            cropped.putalpha(mask)
            self.extracted_sprites.append(cropped)
        else:
            # Pencil line segment split / crop
            cropped = self.current_image.crop((min_x, min_y, max_x, max_y))
            self.extracted_sprites.append(cropped)

        self.redraw_cuts_tray()

    def screen_to_image(self, sx, sy):
        cw = self.canvas.winfo_width()
        ch = self.canvas.winfo_height()
        if not self.current_image or cw == 0 or ch == 0:
            return (0, 0)
        img_w, img_h = self.current_image.size
        eff_scale = self.zoom_level
        disp_w = img_w * eff_scale
        disp_h = img_h * eff_scale
        img_left = (cw - disp_w) / 2 + self.pan_x
        img_top = (ch - disp_h) / 2 + self.pan_y

        ix = (sx - img_left) / eff_scale
        iy = (sy - img_top) / eff_scale
        return (max(0, min(img_w, ix)), max(0, min(img_h, iy)))

    def image_to_screen(self, ix, iy):
        cw = self.canvas.winfo_width()
        ch = self.canvas.winfo_height()
        img_w, img_h = self.current_image.size
        eff_scale = self.zoom_level
        disp_w = img_w * eff_scale
        disp_h = img_h * eff_scale
        img_left = (cw - disp_w) / 2 + self.pan_x
        img_top = (ch - disp_h) / 2 + self.pan_y
        return (img_left + ix * eff_scale, img_top + iy * eff_scale)

    def redraw_canvas(self):
        self.canvas.delete("all")
        if not self.current_image:
            return

        cw = self.canvas.winfo_width()
        ch = self.canvas.winfo_height()
        if cw <= 1 or ch <= 1:
            self.root.after(50, self.redraw_canvas)
            return

        img_w, img_h = self.current_image.size
        eff_scale = self.zoom_level
        disp_w = int(img_w * eff_scale)
        disp_h = int(img_h * eff_scale)

        img_left = (cw - disp_w) / 2 + self.pan_x
        img_top = (ch - disp_h) / 2 + self.pan_y

        # Draw checkerboard background
        sq = 16
        for r in range(0, disp_h, sq):
            for c in range(0, disp_w, sq):
                color = "#2a2b3d" if ((r // sq) + (c // sq)) % 2 == 1 else "#1e1e2e"
                self.canvas.create_rectangle(img_left + c, img_top + r,
                                            img_left + min(c + sq, disp_w), img_top + min(r + sq, disp_h),
                                            fill=color, outline="")

        # Resample nearest neighbor to keep pixels crisp
        scaled_img = self.current_image.resize((disp_w, disp_h), Image.NEAREST)
        self.tk_image = ImageTk.PhotoImage(scaled_img)
        self.canvas.create_image(img_left, img_top, anchor=tk.NW, image=self.tk_image)

        # Draw Grid
        if self.grid_enabled.get():
            c = self.cell_size.get()
            # Verticals
            x = 0
            while x <= img_w:
                sx = img_left + x * eff_scale
                self.canvas.create_line(sx, img_top, sx, img_top + disp_h, fill="#45475a", width=1)
                x += c
            # Horizontals
            y = 0
            while y <= img_h:
                sy = img_top + y * eff_scale
                self.canvas.create_line(img_left, sy, img_left + disp_w, sy, fill="#45475a", width=1)
                y += c

        # Draw Active Cut Line / Lasso
        if len(self.cut_points) >= 2:
            pts = []
            for ix, iy in self.cut_points:
                sx, sy = self.image_to_screen(ix, iy)
                pts.extend([sx, sy])
            stroke_color = "#a6e3a1" if self.cut_mode.get() == "pencil" else "#f38ba8"
            self.canvas.create_line(pts, fill=stroke_color, width=3, capstyle=tk.ROUND, joinstyle=tk.ROUND)

    def redraw_cuts_tray(self):
        self.cuts_canvas.delete("all")
        x_offset = 10
        self._tray_images = []
        for i, sprite in enumerate(self.extracted_sprites):
            thumb = sprite.copy()
            thumb.thumbnail((64, 64), Image.NEAREST)
            tk_thumb = ImageTk.PhotoImage(thumb)
            self._tray_images.append(tk_thumb)

            self.cuts_canvas.create_rectangle(x_offset, 8, x_offset + 64, 72, fill="#181825", outline="#45475a")
            self.cuts_canvas.create_image(x_offset + 32, 40, image=tk_thumb)
            x_offset += 74

    def export_all_zip(self):
        if not self.extracted_sprites:
            messagebox.showinfo("Export", "No sprites have been extracted yet.")
            return

        zip_path = filedialog.asksaveasfilename(
            defaultextension=".zip",
            filetypes=[("ZIP Archive", "*.zip")],
            initialfile=f"{self.image_filename}_sprites.zip"
        )
        if not zip_path:
            return

        with zipfile.ZipFile(zip_path, "w", zipfile.ZIP_DEFLATED) as zf:
            for idx, sprite in enumerate(self.extracted_sprites):
                name = f"{self.image_filename}_sprite_{idx+1:02d}.png"
                temp_png = f"/tmp/{name}"
                sprite.save(temp_png, "PNG")
                zf.write(temp_png, name)
                if os.path.exists(temp_png):
                    os.remove(temp_png)

        messagebox.showinfo("Success", f"Exported {len(self.extracted_sprites)} PNG sprites to:\n{zip_path}")

    def create_animated_gif(self):
        if len(self.extracted_sprites) < 2:
            messagebox.showwarning("GIF Creator", "Need at least 2 extracted sprites to create an animation.")
            return

        gif_path = filedialog.asksaveasfilename(
            defaultextension=".gif",
            filetypes=[("Animated GIF", "*.gif")],
            initialfile=f"{self.image_filename}_anim.gif"
        )
        if not gif_path:
            return

        first = self.extracted_sprites[0]
        rest = self.extracted_sprites[1:]
        first.save(gif_path, save_all=True, append_images=rest, duration=100, loop=0, disposal=2)
        messagebox.showinfo("Success", f"Created animated GIF at:\n{gif_path}")

    def clear_cuts(self):
        self.extracted_sprites.clear()
        self.redraw_cuts_tray()

    def zoom_in(self):
        self.zoom_level = min(20.0, self.zoom_level * 1.3)
        self.redraw_canvas()

    def zoom_out(self):
        self.zoom_level = max(0.2, self.zoom_level / 1.3)
        self.redraw_canvas()

    def zoom_reset(self):
        self.zoom_level = 1.0
        self.pan_x = 0
        self.pan_y = 0
        self.redraw_canvas()

    def on_mouse_wheel(self, event):
        if event.delta > 0:
            self.zoom_in()
        else:
            self.zoom_out()

if __name__ == "__main__":
    root = tk.Tk()
    app = SptitesAndStuffLinux(root)
    root.mainloop()
