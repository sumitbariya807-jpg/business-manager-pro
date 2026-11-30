package com.businessmanager.ui.common;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.pdf.PdfRenderer;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.ActionBar;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.businessmanager.R;
import com.businessmanager.pdf.PdfActions;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Shows the generated PDF inside the app, page by page, with share / WhatsApp / print. */
public class PdfPreviewFragment extends Fragment {

    private static final String ARG_FILE = "filePath", ARG_TITLE = "title", ARG_MESSAGE = "message",
            ARG_EMAIL = "email";
    /** Rendered page width in pixels; enough for sharp text without using much memory. */
    private static final int RENDER_WIDTH = 1240;

    public static Bundle args(File file, String title, String message, @Nullable String email) {
        Bundle b = new Bundle();
        b.putString(ARG_FILE, file.getAbsolutePath());
        b.putString(ARG_TITLE, title);
        b.putString(ARG_MESSAGE, message);
        b.putString(ARG_EMAIL, email == null ? "" : email);
        return b;
    }

    private final ExecutorService renderThread = Executors.newSingleThreadExecutor();
    private final List<Bitmap> pages = new ArrayList<>();
    private PageAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_pdf_preview, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        Bundle a = requireArguments();
        File file = new File(a.getString(ARG_FILE, ""));
        String title = a.getString(ARG_TITLE, "");
        String message = a.getString(ARG_MESSAGE, "");
        ActionBar bar = ((AppCompatActivity) requireActivity()).getSupportActionBar();
        if (bar != null) bar.setTitle(title);

        RecyclerView rv = view.findViewById(R.id.rv_pages);
        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new PageAdapter();
        rv.setAdapter(adapter);
        View progress = view.findViewById(R.id.progress);

        view.findViewById(R.id.btn_whatsapp).setOnClickListener(v -> PdfActions.shareWhatsApp(requireContext(), file, title, message));
        view.findViewById(R.id.btn_share).setOnClickListener(v -> PdfActions.share(requireContext(), file, title, message));
        view.findViewById(R.id.btn_print).setOnClickListener(v -> PdfActions.print(requireContext(), file, title));

        renderThread.execute(() -> {
            List<Bitmap> rendered = new ArrayList<>();
            String error = null;
            try (ParcelFileDescriptor fd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
                 PdfRenderer renderer = new PdfRenderer(fd)) {
                for (int i = 0; i < renderer.getPageCount(); i++) {
                    try (PdfRenderer.Page page = renderer.openPage(i)) {
                        int h = (int) ((float) RENDER_WIDTH * page.getHeight() / page.getWidth());
                        Bitmap bmp = Bitmap.createBitmap(RENDER_WIDTH, h, Bitmap.Config.ARGB_8888);
                        bmp.eraseColor(Color.WHITE);
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                        rendered.add(bmp);
                    }
                }
            } catch (IOException | RuntimeException e) {
                error = e.getMessage();
            }
            String err = error;
            view.post(() -> {
                if (!isAdded()) return;
                progress.setVisibility(View.GONE);
                if (err != null) {
                    Toast.makeText(requireContext(), err, Toast.LENGTH_LONG).show();
                    return;
                }
                pages.clear();
                pages.addAll(rendered);
                adapter.notifyDataSetChanged();
            });
        });
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        renderThread.shutdownNow();
    }

    private final class PageAdapter extends RecyclerView.Adapter<PageAdapter.Holder> {
        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new Holder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_pdf_page, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull Holder h, int position) {
            h.image.setImageBitmap(pages.get(position));
            h.label.setText(getString(R.string.preview_page, position + 1, pages.size()));
        }

        @Override
        public int getItemCount() {
            return pages.size();
        }

        final class Holder extends RecyclerView.ViewHolder {
            final ImageView image;
            final TextView label;

            Holder(View v) {
                super(v);
                image = v.findViewById(R.id.iv_page);
                label = v.findViewById(R.id.tv_page);
            }
        }
    }
}
