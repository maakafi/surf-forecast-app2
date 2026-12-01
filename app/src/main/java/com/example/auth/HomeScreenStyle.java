package com.example.auth;

import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

public final class HomeScreenStyle {

    // Colours used throughout the home screen.
    private static final int PAGE = Color.rgb(245, 248, 247);
    private static final int INK = Color.rgb(14, 46, 54);
    private static final int TEAL = Color.rgb(0, 94, 99);
    private static final int MINT = Color.rgb(223, 244, 236);
    private static final int BLUE = Color.rgb(225, 240, 249);
    private static final int MUTED = Color.rgb(66, 94, 99);
    private static final int BORDER = Color.rgb(215, 227, 225);
    private static final int WHITE = Color.WHITE;

    private HomeScreenStyle() {
        // HomeActivity calls the static apply() method.
    }

    public static void apply(AppCompatActivity activity) {
        // Find the views that HomeActivity already connected to Firebase and navigation.
        ViewGroup originalScreen = activity.findViewById(R.id.main);
        TextView favoriteText = activity.findViewById(R.id.favoriteText);
        Button openFavorite = activity.findViewById(R.id.openFavoriteButton);
        Button setFavorite = activity.findViewById(R.id.setFavoriteButton);

        // These three buttons are found using their original labels.
        Button surfSpots = findButton(originalScreen, "Surf Spots");
        Button waterStatus = findButton(originalScreen, "Water Status");
        Button logOut = findButton(originalScreen, "Log Out");

        // Check everything before moving any views.
        if (originalScreen == null || favoriteText == null || openFavorite == null
                || setFavorite == null || surfSpots == null
                || waterStatus == null || logOut == null) {
            android.util.Log.w("SurfCast", "Home screen IDs or button labels did not match.");
            return;
        }

        // Move the original controls into the new design, keeping their listeners.
        detach(favoriteText);
        detach(openFavorite);
        detach(setFavorite);
        detach(surfSpots);
        detach(waterStatus);
        detach(logOut);

        // Keep the original root so its existing system-bar padding still applies.
        originalScreen.removeAllViews();
        originalScreen.setBackgroundColor(PAGE);

        ScrollView scroll = new ScrollView(activity);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        originalScreen.addView(scroll, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        ));

        LinearLayout page = column(activity);
        int side = dp(activity, 20);
        page.setPadding(side, dp(activity, 16), side, dp(activity, 16));
        scroll.addView(page);

        // 1. Photo header with the app name in the bottom-left corner.
        page.addView(makeHeader(activity), fullWidth(activity, 194, 0));

        // 2. Keep the saved beach, its forecast, and the change action together.
        LinearLayout favoriteCard = column(activity);
        favoriteCard.setBackground(shape(activity, WHITE, 20, BORDER));
        int cardPadding = dp(activity, 18);
        favoriteCard.setPadding(cardPadding, cardPadding, cardPadding, dp(activity, 6));
        page.addView(favoriteCard, fullWidth(activity, -2, 16));

        // Firebase can continue updating this same TextView after the screen loads.
        favoriteText.setTextColor(INK);
        favoriteText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        favoriteText.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        favoriteText.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        favoriteText.setSingleLine(false);
        favoriteText.setPadding(0, 0, 0, 0);
        favoriteCard.addView(favoriteText, fullWidth(activity, -2, 0));

        styleButton(activity, openFavorite, TEAL, WHITE, 14);
        openFavorite.setText("Open beach forecast");
        favoriteCard.addView(openFavorite, fullWidth(activity, -2, 14));

        styleButton(activity, setFavorite, WHITE, TEAL, 12);
        setFavorite.setText("Set favourite beach");
        favoriteCard.addView(setFavorite, fullWidth(activity, -2, 2));

        // 3. The two navigation cards sit next to each other on a normal phone.
        // On narrow screens or with large system text, they stack vertically.
        LinearLayout explore = new LinearLayout(activity);
        boolean stack = activity.getResources().getConfiguration().screenWidthDp < 340
                || activity.getResources().getConfiguration().fontScale > 1.25f;

        explore.setOrientation(stack ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        explore.setBaselineAligned(false);
        page.addView(explore, fullWidth(activity, -2, 16));

        addTile(activity, explore, surfSpots, "Surf Spots", MINT, stack, false);
        addTile(activity, explore, waterStatus, "Water Status", BLUE, stack, true);

        // 4. Log out is available at the bottom without competing with the forecast.
        styleButton(activity, logOut, PAGE, MUTED, 12);
        logOut.setText("Log out");
        page.addView(logOut, fullWidth(activity, -2, 12));
    }

    private static FrameLayout makeHeader(AppCompatActivity activity) {
        FrameLayout header = new FrameLayout(activity);
        header.setBackground(shape(activity, TEAL, 22, 0));
        header.setClipToOutline(true);

        GradientDrawable ocean = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{
                        Color.rgb(14, 63, 83),
                        Color.rgb(17, 119, 127),
                        Color.rgb(117, 192, 175)
                }
        );

        View base = new View(activity);
        base.setBackground(ocean);
        header.addView(base, fillFrame());

        // Look for surf_home.jpg or surf_home.png in res/drawable-nodpi.
        // The gradient remains visible if you haven't added the photo yet.
        int photoId = activity.getResources().getIdentifier(
                "surf_home", "drawable", activity.getPackageName()
        );

        if (photoId != 0) {
            ImageView photo = new ImageView(activity);
            photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
            photo.setImageResource(photoId);
            photo.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            header.addView(photo, fillFrame());
        }

        // Darken the bottom of the image so white text stays readable.
        View shade = new View(activity);
        shade.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{Color.TRANSPARENT, Color.argb(195, 4, 28, 38)}
        ));
        header.addView(shade, fillFrame());

        TextView title = new TextView(activity);
        title.setText("SurfCast");
        title.setTextColor(WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 38);
        title.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        title.setIncludeFontPadding(false);

        FrameLayout.LayoutParams titleParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.START
        );
        titleParams.setMarginStart(dp(activity, 20));
        titleParams.bottomMargin = dp(activity, 19);
        header.addView(title, titleParams);

        return header;
    }

    private static void addTile(
            AppCompatActivity activity,
            LinearLayout parent,
            Button button,
            String label,
            int color,
            boolean stack,
            boolean second
    ) {
        styleButton(activity, button, color, INK, 18);
        button.setText(label);
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        button.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        button.setMinimumHeight(dp(activity, stack ? 60 : 82));
        button.setMinHeight(dp(activity, stack ? 60 : 82));

        LinearLayout.LayoutParams params;

        if (stack) {
            params = fullWidth(activity, -2, second ? 10 : 0);
        } else {
            // Equal weights give the cards the same width.
            params = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
            );
            if (second) {
                params.setMarginStart(dp(activity, 10));
            }
        }

        parent.addView(button, params);
    }

    private static void styleButton(
            AppCompatActivity activity,
            Button button,
            int backgroundColor,
            int textColor,
            int radius
    ) {
        // Public Android API. This fixes the restricted AppCompat tint warning.
        button.setBackgroundTintList(null);

        GradientDrawable surface = shape(activity, backgroundColor, radius, 0);
        int rippleColor = backgroundColor == TEAL
                ? Color.argb(45, 255, 255, 255)
                : Color.argb(26, 0, 75, 80);

        button.setBackground(new RippleDrawable(
                ColorStateList.valueOf(rippleColor), surface, null
        ));

        button.setStateListAnimator(null);
        button.setElevation(0);
        button.setAllCaps(false);
        button.setSingleLine(false);
        button.setEllipsize(null);
        button.setGravity(Gravity.CENTER);
        button.setTextColor(textColor);
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        button.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        button.setMinWidth(0);
        button.setMinimumWidth(0);
        button.setMinHeight(dp(activity, 48));
        button.setMinimumHeight(dp(activity, 48));
        button.setPadding(
                dp(activity, 14), dp(activity, 8),
                dp(activity, 14), dp(activity, 8)
        );
    }

    // Search nested layouts, since the original buttons may be inside a container.
    private static Button findButton(View view, String label) {
        if (view instanceof Button) {
            Button button = (Button) view;
            CharSequence text = button.getText();

            if (!TextUtils.isEmpty(text)
                    && label.equalsIgnoreCase(text.toString().trim())) {
                return button;
            }
        }

        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                Button result = findButton(group.getChildAt(i), label);
                if (result != null) {
                    return result;
                }
            }
        }

        return null;
    }

    private static void detach(View view) {
        if (view.getParent() instanceof ViewGroup) {
            ((ViewGroup) view.getParent()).removeView(view);
        }
    }

    private static LinearLayout column(AppCompatActivity activity) {
        LinearLayout layout = new LinearLayout(activity);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private static GradientDrawable shape(
            AppCompatActivity activity, int color, int radius, int borderColor
    ) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(activity, radius));

        if (borderColor != 0) {
            drawable.setStroke(dp(activity, 1), borderColor);
        }

        return drawable;
    }

    private static LinearLayout.LayoutParams fullWidth(
            AppCompatActivity activity, int height, int topMargin
    ) {
        // A negative height is an Android layout constant such as WRAP_CONTENT.
        int pixels = height < 0 ? height : dp(activity, height);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, pixels
        );
        params.topMargin = dp(activity, topMargin);
        return params;
    }

    private static FrameLayout.LayoutParams fillFrame() {
        return new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
        );
    }

    private static int dp(AppCompatActivity activity, int value) {
        return Math.round(value * activity.getResources().getDisplayMetrics().density);
    }
}