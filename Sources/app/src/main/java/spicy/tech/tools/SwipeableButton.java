package spicy.tech.tools;

import android.content.Context;
import android.util.AttributeSet;
import android.view.GestureDetector;
import android.view.MotionEvent;

public class SwipeableButton extends androidx.appcompat.widget.AppCompatButton {

    public interface SwipeListener {
        void onSwipeLeft();
        void onSwipeRight();
    }
    
    private SwipeListener swipeListener;
    private GestureDetector gestureDetector;

    public void setSwipeListener(SwipeListener listener) {
        this.swipeListener = listener;
    }

    public SwipeableButton(Context context) {
        super(context);
        init();
    }

    public SwipeableButton(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public SwipeableButton(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        gestureDetector = new GestureDetector(getContext(), new GestureDetector.SimpleOnGestureListener() {
            private static final int SWIPE_THRESHOLD = 50;
            private static final int SWIPE_VELOCITY_THRESHOLD = 50;

            @Override
            public boolean onFling(MotionEvent e1, MotionEvent e2, float velocityX, float velocityY) {
                if (e1 == null || e2 == null) return false;
                float diffY = e2.getY() - e1.getY();
                float diffX = e2.getX() - e1.getX();
                if (Math.abs(diffX) > Math.abs(diffY)) {
                    if (Math.abs(diffX) > SWIPE_THRESHOLD && Math.abs(velocityX) > SWIPE_VELOCITY_THRESHOLD) {
                        if (diffX > 0) {
                            if (swipeListener != null) swipeListener.onSwipeRight();
                        } else {
                            if (swipeListener != null) swipeListener.onSwipeLeft();
                        }
                        return true;
                    }
                }
                return false;
            }
            
            @Override
            public boolean onDown(MotionEvent e) {
                return true;
            }
        });
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        boolean handled = gestureDetector.onTouchEvent(event);
        return handled || super.onTouchEvent(event);
    }
}
