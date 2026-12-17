package wtf.uhoh.newsoftkeyboard.app.ime;

import android.content.Context;
import android.os.Build;
import android.os.Bundle;
import android.util.Size;
import android.view.LayoutInflater;
import android.view.View;
import android.view.autofill.AutofillManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InlineSuggestion;
import android.view.inputmethod.InlineSuggestionsRequest;
import android.view.inputmethod.InlineSuggestionsResponse;
import android.widget.inline.InlinePresentationSpec;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;
import androidx.autofill.inline.UiVersions;
import androidx.autofill.inline.v1.InlineSuggestionUi;
import java.util.ArrayList;
import java.util.List;
import net.evendanan.pixel.ScrollViewAsMainChild;
import wtf.uhoh.newsoftkeyboard.R;
import wtf.uhoh.newsoftkeyboard.app.keyboards.views.KeyboardView;
import wtf.uhoh.newsoftkeyboard.base.utils.Logger;

public abstract class ImeInlineSuggestions extends ImeSuggestionsController {

  private static final androidx.arch.core.util.Function<List<InlineSuggestion>, Void>
      NOOP_SHOW_SUGGESTIONS = suggestions -> null;
  private static final Runnable NOOP_ACTION = () -> {};
  private final InlineSuggestionsCallbacks mInlineSuggestionsCallbacks =
      new InlineSuggestionsCallbacks();

  private InlineSuggestionsAction mInlineSuggestionAction =
      new InlineSuggestionsAction(NOOP_SHOW_SUGGESTIONS, NOOP_ACTION);
  @Nullable private AutofillStripAction mAutofillStripAction;
  @Nullable private List<InlineSuggestion> mPendingInlineSuggestions;
  private boolean mAutofillRequestIssuedForCurrentEditor;

  @Override
  public void onCreate() {
    super.onCreate();
    mInlineSuggestionsCallbacks.attach(this);
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      mInlineSuggestionAction =
          new InlineSuggestionsAction(
              mInlineSuggestionsCallbacks::showSuggestions,
              mInlineSuggestionsCallbacks::removeActionStrip);
    } else {
      mInlineSuggestionAction =
          new InlineSuggestionsAction(
              NOOP_SHOW_SUGGESTIONS, mInlineSuggestionsCallbacks::removeActionStrip);
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      mAutofillStripAction =
          new AutofillStripAction(mInlineSuggestionsCallbacks::onAutofillStripActionPressed);
    } else {
      mAutofillStripAction = null;
    }
  }

  @Override
  public void onFinishInputView(boolean finishingInput) {
    super.onFinishInputView(finishingInput);
    mPendingInlineSuggestions = null;
    cleanUpInlineLayouts(true);
    removeActionStrip();
    removeAutofillStripAction();
  }

  @Override
  public void onFinishInput() {
    super.onFinishInput();
    mPendingInlineSuggestions = null;
    mAutofillRequestIssuedForCurrentEditor = false;
  }

  @Override
  public void onStartInput(EditorInfo attribute, boolean restarting) {
    super.onStartInput(attribute, restarting);
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      mAutofillRequestIssuedForCurrentEditor = false;
    }
  }

  @Override
  public void onStartInputView(EditorInfo attribute, boolean restarting) {
    super.onStartInputView(attribute, restarting);
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      maybeAttachAutofillStripAction(attribute, restarting);
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && mPendingInlineSuggestions != null) {
      final var inputViewContainer = getInputViewContainer();
      if (inputViewContainer != null) {
        final var pending = mPendingInlineSuggestions;
        mPendingInlineSuggestions = null;
        attachInlineSuggestionsStripAction(inputViewContainer, pending);
      }
    }
  }

  @Override
  protected boolean handleCloseRequest() {
    return super.handleCloseRequest() || cleanUpInlineLayouts(true);
  }

  @RequiresApi(Build.VERSION_CODES.R)
  @Nullable
  @Override
  public InlineSuggestionsRequest onCreateInlineSuggestionsRequest(@NonNull Bundle uiExtras) {
    final var inputViewContainer = getInputViewContainer();
    // min size is a thumb
    final Size smallestSize =
        new Size(
            getResources().getDimensionPixelOffset(R.dimen.inline_suggestion_min_width),
            getResources().getDimensionPixelOffset(R.dimen.inline_suggestion_min_height));
    // max size is the keyboard; fall back to display width on cold start before the input view
    // container is created or laid out so Android does not mark inline suggestions unsupported.
    final int containerWidth = inputViewContainer != null ? inputViewContainer.getWidth() : 0;
    final int fallbackWidth = getResources().getDisplayMetrics().widthPixels;
    final int maxWidth =
        Math.max(smallestSize.getWidth(), containerWidth > 0 ? containerWidth : fallbackWidth);
    final int maxHeight =
        Math.max(
            smallestSize.getHeight(),
            getResources().getDimensionPixelOffset(R.dimen.inline_suggestion_max_height));
    final Size biggestSize = new Size(maxWidth, maxHeight);

    UiVersions.StylesBuilder stylesBuilder = UiVersions.newStylesBuilder();

    InlineSuggestionUi.Style style = InlineSuggestionUi.newStyleBuilder().build();
    stylesBuilder.addStyle(style);

    Bundle stylesBundle = stylesBuilder.build();

    InlinePresentationSpec spec =
        new InlinePresentationSpec.Builder(smallestSize, biggestSize)
            .setStyle(stylesBundle)
            .build();

    List<InlinePresentationSpec> specList = new ArrayList<>();
    specList.add(spec);

    InlineSuggestionsRequest.Builder builder = new InlineSuggestionsRequest.Builder(specList);

    return builder
        .setMaxSuggestionCount(InlineSuggestionsRequest.SUGGESTION_COUNT_UNLIMITED)
        .build();
  }

  @RequiresApi(Build.VERSION_CODES.R)
  @Override
  public boolean onInlineSuggestionsResponse(@NonNull InlineSuggestionsResponse response) {
    final List<InlineSuggestion> inlineSuggestions = response.getInlineSuggestions();

    if (inlineSuggestions.isEmpty()) {
      mPendingInlineSuggestions = null;
      cleanUpInlineLayouts(true);
      removeActionStrip();
      return false;
    }

    final var inputViewContainer = getInputViewContainer();
    if (inputViewContainer == null) {
      mPendingInlineSuggestions = new ArrayList<>(inlineSuggestions);
      return true;
    }
    mPendingInlineSuggestions = null;
    attachInlineSuggestionsStripAction(inputViewContainer, inlineSuggestions);
    return true;
  }

  @RequiresApi(Build.VERSION_CODES.R)
  private void attachInlineSuggestionsStripAction(
      @NonNull wtf.uhoh.newsoftkeyboard.app.keyboards.views.KeyboardViewContainerView container,
      @NonNull List<InlineSuggestion> inlineSuggestions) {
    mInlineSuggestionAction.onNewSuggestions(inlineSuggestions);
    container.addStripAction(mInlineSuggestionAction, true);
    container.setActionsStripVisibility(true);
  }

  private void removeActionStrip() {
    final var inputViewContainer = getInputViewContainer();
    if (inputViewContainer != null) {
      inputViewContainer.removeStripAction(mInlineSuggestionAction);
    }
  }

  private boolean cleanUpInlineLayouts(boolean reshowStandardKeyboard) {
    if (reshowStandardKeyboard) {
      View standardKeyboardView = (View) getInputView();
      if (standardKeyboardView != null) {
        standardKeyboardView.setVisibility(View.VISIBLE);
      }
    }
    var inputViewContainer = getInputViewContainer();
    if (inputViewContainer != null) {
      if (inputViewContainer.findViewById(R.id.inline_suggestions_list)
          instanceof ScrollViewAsMainChild lister) {
        lister.removeAllListItems();
        inputViewContainer.removeView(lister);
        return true;
      }
    }
    return false;
  }

  @RequiresApi(Build.VERSION_CODES.R)
  private Void showSuggestions(List<InlineSuggestion> inlineSuggestions) {
    cleanUpInlineLayouts(false);

    var inputViewContainer = getInputViewContainer();
    Context viewContext = inputViewContainer.getContext();
    var lister =
        (ScrollViewAsMainChild)
            LayoutInflater.from(viewContext)
                .inflate(R.layout.inline_suggestions_list, inputViewContainer, false);
    final var actualInputView = (KeyboardView) getInputView();
    actualInputView.resetInputView();
    var params = lister.getLayoutParams();
    params.height = inputViewContainer.getHeight();
    params.width = inputViewContainer.getWidth();
    lister.setLayoutParams(params);
    lister.setBackground(actualInputView.getBackground());
    inputViewContainer.addView(lister);

    // inflating all inline-suggestion view and pushing into the linear-layout
    // I could not find a way to use RecyclerView for this
    var size =
        new Size(
            actualInputView.getWidth(),
            getResources().getDimensionPixelOffset(R.dimen.inline_suggestion_min_height));

    // breaking suggestions to priority while keeping deterministic slot positions across async IPC
    var ordered = new ArrayList<InlineSuggestion>(inlineSuggestions.size());
    for (InlineSuggestion inlineSuggestion : inlineSuggestions) {
      if (inlineSuggestion.getInfo().isPinned()) ordered.add(inlineSuggestion);
    }
    for (InlineSuggestion inlineSuggestion : inlineSuggestions) {
      if (!inlineSuggestion.getInfo().isPinned()) ordered.add(inlineSuggestion);
    }
    final View[] inflatedBySlot = new View[ordered.size()];
    for (int slot = 0; slot < ordered.size(); slot++) {
      addInlineSuggestionToList(
          viewContext, lister, size, ordered.get(slot), slot, inflatedBySlot);
    }

    actualInputView.setVisibility(View.GONE);
    return null;
  }

  @RequiresApi(Build.VERSION_CODES.O)
  private void maybeAttachAutofillStripAction(@Nullable EditorInfo attribute, boolean restarting) {
    if (mAutofillStripAction == null) return;
    var inputViewContainer = getInputViewContainer();
    if (inputViewContainer == null) return;
    if (attribute == null || !shouldOfferAutofill(attribute)) {
      inputViewContainer.removeStripAction(mAutofillStripAction);
      return;
    }
    inputViewContainer.addStripAction(mAutofillStripAction, true);
    inputViewContainer.setActionsStripVisibility(true);
    if (!restarting && !mAutofillRequestIssuedForCurrentEditor) {
      if (requestAutofillFromIme()) {
        mAutofillRequestIssuedForCurrentEditor = true;
      }
    }
  }

  private void removeAutofillStripAction() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && mAutofillStripAction != null) {
      var inputViewContainer = getInputViewContainer();
      if (inputViewContainer != null) {
        inputViewContainer.removeStripAction(mAutofillStripAction);
      }
    }
  }

  @RequiresApi(Build.VERSION_CODES.O)
  protected boolean shouldOfferAutofill(@NonNull EditorInfo attribute) {
    AutofillManager manager = getSystemService(AutofillManager.class);
    if (manager == null || !manager.isEnabled()) return false;
    final int inputClass = attribute.inputType & EditorInfo.TYPE_MASK_CLASS;
    return inputClass == EditorInfo.TYPE_CLASS_TEXT
        || inputClass == EditorInfo.TYPE_CLASS_NUMBER
        || inputClass == EditorInfo.TYPE_CLASS_PHONE
        || inputClass == EditorInfo.TYPE_CLASS_DATETIME;
  }

  @RequiresApi(Build.VERSION_CODES.O)
  protected boolean requestAutofillFromIme() {
    AutofillManager manager = getSystemService(AutofillManager.class);
    if (manager == null) return false;
    View anchor = null;
    var dialog = getWindow();
    if (dialog != null) {
      var window = dialog.getWindow();
      if (window != null) {
        anchor = window.getDecorView();
      }
    }
    if (anchor == null) return false;
    try {
      if (manager.showAutofillDialog(anchor)) {
        return true;
      }
      manager.requestAutofill(anchor);
      return true;
    } catch (RuntimeException exception) {
      Logger.w(
          "NSK_Autofill",
          "requestAutofill failed for %s",
          exception.getMessage() == null ? "unknown reason" : exception.getMessage());
      return false;
    }
  }

  @RequiresApi(Build.VERSION_CODES.O)
  private void onAutofillStripActionPressed() {
    requestAutofillFromIme();
  }

  @RequiresApi(Build.VERSION_CODES.R)
  private void addInlineSuggestionToList(
      @NonNull Context viewContext,
      @NonNull ScrollViewAsMainChild lister,
      @NonNull Size size,
      @NonNull InlineSuggestion inlineSuggestion,
      int slotIndex,
      @NonNull View[] inflatedBySlot) {
    var info = inlineSuggestion.getInfo();
    Logger.i(
        "NSK_Suggestion",
        "Suggestion source '%s', is pinned %s, type '%s', hints '%s'",
        info.getSource(),
        info.isPinned(),
        info.getType(),
        String.join(",", info.getAutofillHints()));
    inlineSuggestion.inflate(
        viewContext,
        size,
        getMainExecutor(),
        v -> {
          if (v == null || lister.getParent() == null) return;
          v.setOnClickListener(v1 -> cleanUpInlineLayouts(true));
          inflatedBySlot[slotIndex] = v;
          int insertAt = 0;
          for (int i = 0; i < slotIndex; i++) {
            if (inflatedBySlot[i] != null) insertAt++;
          }
          lister.addListItemAt(v, insertAt);
        });
  }

  private static final class InlineSuggestionsCallbacks {
    private ImeInlineSuggestions mHost;

    void attach(@NonNull ImeInlineSuggestions host) {
      mHost = host;
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private Void showSuggestions(@NonNull List<InlineSuggestion> inlineSuggestions) {
      return mHost.showSuggestions(inlineSuggestions);
    }

    private void removeActionStrip() {
      mHost.removeActionStrip();
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private void onAutofillStripActionPressed() {
      mHost.onAutofillStripActionPressed();
    }
  }
}
