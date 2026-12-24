package dev.aldi.sayuti.editor.view.palette;

import android.content.Context;
import android.view.ViewGroup;

import com.besome.sketch.beans.ViewBean;
import com.besome.sketch.editor.view.AndroidxOrMaterialView;
import com.besome.sketch.editor.view.palette.IconBase;

import mod.agus.jcoderz.beans.ViewBeans;
import pro.sketchware.R;

public class IconShapeableImageView extends IconBase implements AndroidxOrMaterialView {

    public IconShapeableImageView(Context context) {
        super(context);
        setWidgetImage(R.drawable.ic_mtrl_camera);
        setWidgetName("ShapeableImageView");
    }

    @Override
    public ViewBean getBean() {
        ViewBean viewBean = new ViewBean();
        viewBean.type = ViewBeans.VIEW_TYPE_WIDGET_SHAPEABLEIMAGEVIEW;
        viewBean.layout.width = ViewGroup.LayoutParams.WRAP_CONTENT;
        viewBean.layout.height = ViewGroup.LayoutParams.WRAP_CONTENT;
        viewBean.image.resName = "default_image";
        viewBean.convert = "com.google.android.material.imageview.ShapeableImageView";
        return viewBean;
    }
}
