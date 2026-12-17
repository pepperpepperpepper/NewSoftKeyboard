package wtf.uhoh.newsoftkeyboard.app.ime;

import static org.mockito.ArgumentMatchers.any;

import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InlineSuggestion;
import android.view.inputmethod.InlineSuggestionInfo;
import android.view.inputmethod.InlineSuggestionsResponse;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.inline.InlineContentView;
import androidx.core.util.Pair;
import java.util.Arrays;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import net.evendanan.pixel.ScrollViewAsMainChild;
import org.junit.Assert;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mockito;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import wtf.uhoh.newsoftkeyboard.R;
import wtf.uhoh.newsoftkeyboard.testing.NskRobolectricTestRunner;

@RunWith(NskRobolectricTestRunner.class)
@Config(sdk = Build.VERSION_CODES.R)
public class ImeServiceInlineSuggestionsTest extends ImeServiceBaseTest {
  private static InlineSuggestionsResponse mockResponse(InlineContentView... views) {
    return mockResponse(new String[0], views);
  }

  private static InlineSuggestionsResponse mockResponse(
      String[] hints, InlineContentView... views) {
    var response = Mockito.mock(InlineSuggestionsResponse.class);
    Mockito.doReturn(
            Arrays.stream(views)
                .map(v -> Pair.create(Mockito.mock(InlineSuggestion.class), v))
                .map(
                    p -> {
                      Mockito.doAnswer(
                              i -> {
                                Consumer<InlineContentView> callback = i.getArgument(3);
                                callback.accept(p.second);
                                return null;
                              })
                          .when(p.first)
                          .inflate(any(), any(), any(), any());

                      var info = Mockito.mock(InlineSuggestionInfo.class);
                      Mockito.doReturn("android:autofill:action").when(info).getType();
                      Mockito.doReturn("android:autofill").when(info).getSource();
                      Mockito.doReturn(false).when(info).isPinned();
                      Mockito.doReturn(hints).when(info).getAutofillHints();
                      Mockito.doReturn(info).when(p.first).getInfo();

                      return p.first;
                    })
                .collect(Collectors.toList()))
        .when(response)
        .getInlineSuggestions();
    return response;
  }

  @Test
  public void testActionStripNotAddedIfEmptySuggestions() {
    simulateOnStartInputFlow();
    Assert.assertNull(
        mImeServiceUnderTest
            .getInputViewContainer()
            .findViewById(R.id.inline_suggestions_strip_root));
    Assert.assertFalse(mImeServiceUnderTest.onInlineSuggestionsResponse(mockResponse()));
    Assert.assertNull(
        mImeServiceUnderTest
            .getInputViewContainer()
            .findViewById(R.id.inline_suggestions_strip_root));
  }

  @Test
  public void testActionStripAdded() {
    simulateOnStartInputFlow();
    mImeServiceUnderTest.onInlineSuggestionsResponse(
        mockResponse(Mockito.mock(InlineContentView.class)));
    Assert.assertNotNull(
        mImeServiceUnderTest
            .getInputViewContainer()
            .findViewById(R.id.inline_suggestions_strip_root));
    TextView countText =
        mImeServiceUnderTest
            .getInputViewContainer()
            .findViewById(R.id.inline_suggestions_strip_text);
    Assert.assertNotNull(countText);
    Assert.assertEquals("1", countText.getText().toString());
  }

  @Test
  public void testActionStripAddedForGeneric() {
    simulateOnStartInputFlow();
    mImeServiceUnderTest.onInlineSuggestionsResponse(
        mockResponse(Mockito.mock(InlineContentView.class)));
    ImageView icon =
        mImeServiceUnderTest
            .getInputViewContainer()
            .findViewById(R.id.inline_suggestions_strip_icon);
    Assert.assertEquals(
        R.drawable.ic_inline_suggestions,
        Shadows.shadowOf(icon.getDrawable()).getCreatedFromResId());
  }

  @Test
  public void testActionStripAddedForUnknown() {
    simulateOnStartInputFlow();
    mImeServiceUnderTest.onInlineSuggestionsResponse(
        mockResponse(
            new String[] {"I", "do", "not", "know"}, Mockito.mock(InlineContentView.class)));
    ImageView icon =
        mImeServiceUnderTest
            .getInputViewContainer()
            .findViewById(R.id.inline_suggestions_strip_icon);
    Assert.assertEquals(
        R.drawable.ic_inline_suggestions,
        Shadows.shadowOf(icon.getDrawable()).getCreatedFromResId());
  }

  @Test
  public void testActionStripAddedForAi() {
    simulateOnStartInputFlow();
    mImeServiceUnderTest.onInlineSuggestionsResponse(
        mockResponse(new String[] {"aiai", "newFeature"}, Mockito.mock(InlineContentView.class)));
    ImageView icon =
        mImeServiceUnderTest
            .getInputViewContainer()
            .findViewById(R.id.inline_suggestions_strip_icon);
    Assert.assertEquals(
        R.drawable.ic_inline_suggestions_ai,
        Shadows.shadowOf(icon.getDrawable()).getCreatedFromResId());
  }

  @Test
  public void testActionStripAddedForSmartReply() {
    simulateOnStartInputFlow();
    mImeServiceUnderTest.onInlineSuggestionsResponse(
        mockResponse(new String[] {"aiai", "smartReply"}, Mockito.mock(InlineContentView.class)));
    ImageView icon =
        mImeServiceUnderTest
            .getInputViewContainer()
            .findViewById(R.id.inline_suggestions_strip_icon);
    Assert.assertEquals(
        R.drawable.ic_inline_suggestions_ai_reply,
        Shadows.shadowOf(icon.getDrawable()).getCreatedFromResId());

    mImeServiceUnderTest.onInlineSuggestionsResponse(
        mockResponse(new String[] {"smartReply"}, Mockito.mock(InlineContentView.class)));
    icon =
        mImeServiceUnderTest
            .getInputViewContainer()
            .findViewById(R.id.inline_suggestions_strip_icon);
    Assert.assertEquals(
        R.drawable.ic_inline_suggestions_ai_reply,
        Shadows.shadowOf(icon.getDrawable()).getCreatedFromResId());
  }

  @Test
  public void testCreatesCorrectRequest() {
    simulateOnStartInputFlow();
    var request = mImeServiceUnderTest.onCreateInlineSuggestionsRequest(new Bundle());
    Assert.assertNotNull(request);
    var specs = request.getInlinePresentationSpecs();
    Assert.assertEquals(1, specs.size());
  }

  @Test
  public void testShowsSuggestionsOnClickAction() {
    simulateOnStartInputFlow();
    var inlineView1 = Mockito.mock(InlineContentView.class);
    var inlineView2 = Mockito.mock(InlineContentView.class);
    mImeServiceUnderTest.onInlineSuggestionsResponse(mockResponse(inlineView1, inlineView2));
    var rootView =
        mImeServiceUnderTest
            .getInputViewContainer()
            .findViewById(R.id.inline_suggestions_strip_root);
    TextView countText =
        mImeServiceUnderTest
            .getInputViewContainer()
            .findViewById(R.id.inline_suggestions_strip_text);
    Assert.assertEquals("2", countText.getText().toString());

    Assert.assertNull(
        mImeServiceUnderTest.getInputViewContainer().findViewById(R.id.inline_suggestions_list));

    Shadows.shadowOf(rootView).getOnClickListener().onClick(rootView);
    // removed icon from action strip
    Assert.assertNull(
        mImeServiceUnderTest
            .getInputViewContainer()
            .findViewById(R.id.inline_suggestions_strip_root));

    var scroller =
        (ScrollViewAsMainChild)
            mImeServiceUnderTest.getInputViewContainer().findViewById(R.id.inline_suggestions_list);
    Assert.assertNotNull(scroller);
    Assert.assertEquals(2, scroller.getItemsCount());

    Assert.assertEquals(View.GONE, ((View) mImeServiceUnderTest.getInputView()).getVisibility());
  }

  @Test
  public void testPrioritizePinnedSuggestions() {
    simulateOnStartInputFlow();
    var inlineView1 = Mockito.mock(InlineContentView.class);
    var inlineView2 = Mockito.mock(InlineContentView.class);
    var inlineView3Pinned = Mockito.mock(InlineContentView.class);
    var inlineView4 = Mockito.mock(InlineContentView.class);
    var inlineView5Pinned = Mockito.mock(InlineContentView.class);

    var response =
        mockResponse(inlineView1, inlineView2, inlineView3Pinned, inlineView4, inlineView5Pinned);
    var inlineSuggestion3 = response.getInlineSuggestions().get(2).getInfo();
    Mockito.doReturn(true).when(inlineSuggestion3).isPinned();
    var inlineSuggestion5 = response.getInlineSuggestions().get(4).getInfo();
    Mockito.doReturn(true).when(inlineSuggestion5).isPinned();

    mImeServiceUnderTest.onInlineSuggestionsResponse(response);
    var rootView =
        mImeServiceUnderTest
            .getInputViewContainer()
            .findViewById(R.id.inline_suggestions_strip_root);
    Shadows.shadowOf(rootView).getOnClickListener().onClick(rootView);
    var scroller =
        (ScrollViewAsMainChild)
            mImeServiceUnderTest.getInputViewContainer().findViewById(R.id.inline_suggestions_list);

    Assert.assertNotNull(scroller);
    Assert.assertEquals(5, scroller.getItemsCount());

    var itemsHolder = (ViewGroup) scroller.getChildAt(0);

    Assert.assertSame(inlineView3Pinned, itemsHolder.getChildAt(0));
    Assert.assertSame(inlineView5Pinned, itemsHolder.getChildAt(1));
    Assert.assertSame(inlineView1, itemsHolder.getChildAt(2));
    Assert.assertSame(inlineView2, itemsHolder.getChildAt(3));
    Assert.assertSame(inlineView4, itemsHolder.getChildAt(4));
  }

  @Test
  public void testClosesInlineSuggestionsOnPick() {
    simulateOnStartInputFlow();
    var inlineView1 = Mockito.mock(InlineContentView.class);
    var inlineView2 = Mockito.mock(InlineContentView.class);
    mImeServiceUnderTest.onInlineSuggestionsResponse(mockResponse(inlineView1, inlineView2));
    var rootView =
        mImeServiceUnderTest
            .getInputViewContainer()
            .findViewById(R.id.inline_suggestions_strip_root);

    Shadows.shadowOf(rootView).getOnClickListener().onClick(rootView);

    var lister =
        (ScrollViewAsMainChild)
            mImeServiceUnderTest.getInputViewContainer().findViewById(R.id.inline_suggestions_list);

    Assert.assertEquals(View.GONE, ((View) mImeServiceUnderTest.getInputView()).getVisibility());

    Assert.assertEquals(2, lister.getItemsCount());

    Mockito.verify(inlineView1).setOnClickListener(Mockito.notNull());
    Mockito.verify(inlineView2).setOnClickListener(Mockito.notNull());
  }

  @Test
  public void testCreatesRequestAndQueuesSuggestionsBeforeInputViewCreated() {
    var coldController = org.robolectric.Robolectric.buildService(getServiceClass());
    var coldService = coldController.create().get();
    try {
      Assert.assertNull(coldService.getInputViewContainer());
      var request = coldService.onCreateInlineSuggestionsRequest(new Bundle());
      Assert.assertNotNull(request);
      var specs = request.getInlinePresentationSpecs();
      Assert.assertEquals(1, specs.size());
      Assert.assertTrue(
          specs.get(0).getMaxSize().getWidth() >= specs.get(0).getMinSize().getWidth());

      Assert.assertTrue(
          coldService.onInlineSuggestionsResponse(
              mockResponse(
                  Mockito.mock(InlineContentView.class), Mockito.mock(InlineContentView.class))));
      coldService.onCreateInputView();
      coldService.onStartInputView(createEditorInfoTextWithSuggestionsForSetUp(), false);
      Assert.assertNotNull(coldService.getInputViewContainer());
      TextView countText =
          coldService.getInputViewContainer().findViewById(R.id.inline_suggestions_strip_text);
      Assert.assertNotNull(countText);
      Assert.assertEquals("2", countText.getText().toString());
    } finally {
      coldController.destroy();
    }
  }

  @Test
  public void testEmptySuggestionsResponseClearsExistingStripAction() {
    simulateOnStartInputFlow();
    mImeServiceUnderTest.onInlineSuggestionsResponse(
        mockResponse(Mockito.mock(InlineContentView.class)));
    Assert.assertNotNull(
        mImeServiceUnderTest
            .getInputViewContainer()
            .findViewById(R.id.inline_suggestions_strip_root));

    Assert.assertFalse(mImeServiceUnderTest.onInlineSuggestionsResponse(mockResponse()));
    Assert.assertNull(
        mImeServiceUnderTest
            .getInputViewContainer()
            .findViewById(R.id.inline_suggestions_strip_root));
  }

  @Test
  public void testPreservesDatasetOrderWhenAsyncInflationCompletesOutOfOrder() {
    simulateOnStartInputFlow();
    var viewLogin = Mockito.mock(InlineContentView.class);
    var viewSecondLogin = Mockito.mock(InlineContentView.class);
    var viewPick = Mockito.mock(InlineContentView.class);

    @SuppressWarnings("unchecked")
    Consumer<InlineContentView>[] callbacks = new Consumer[3];
    var s0 = Mockito.mock(InlineSuggestion.class);
    var s1 = Mockito.mock(InlineSuggestion.class);
    var s2 = Mockito.mock(InlineSuggestion.class);
    InlineSuggestion[] suggestions = new InlineSuggestion[] {s0, s1, s2};
    for (int idx = 0; idx < suggestions.length; idx++) {
      final int slot = idx;
      var info = Mockito.mock(InlineSuggestionInfo.class);
      Mockito.doReturn("android:autofill:suggestion").when(info).getType();
      Mockito.doReturn("android:autofill").when(info).getSource();
      Mockito.doReturn(false).when(info).isPinned();
      Mockito.doReturn(new String[0]).when(info).getAutofillHints();
      Mockito.doReturn(info).when(suggestions[slot]).getInfo();
      Mockito.doAnswer(
              invocation -> {
                callbacks[slot] = invocation.getArgument(3);
                return null;
              })
          .when(suggestions[slot])
          .inflate(any(), any(), any(), any());
    }
    var response = Mockito.mock(InlineSuggestionsResponse.class);
    Mockito.doReturn(Arrays.asList(suggestions)).when(response).getInlineSuggestions();

    mImeServiceUnderTest.onInlineSuggestionsResponse(response);
    var rootView =
        mImeServiceUnderTest
            .getInputViewContainer()
            .findViewById(R.id.inline_suggestions_strip_root);
    Shadows.shadowOf(rootView).getOnClickListener().onClick(rootView);

    // Deliver inflation callbacks out-of-order: last ("Pick a login…") first, then first, then
    // middle.
    callbacks[2].accept(viewPick);
    callbacks[0].accept(viewLogin);
    callbacks[1].accept(viewSecondLogin);

    var scroller =
        (ScrollViewAsMainChild)
            mImeServiceUnderTest.getInputViewContainer().findViewById(R.id.inline_suggestions_list);
    Assert.assertNotNull(scroller);
    Assert.assertEquals(3, scroller.getItemsCount());
    var itemsHolder = (ViewGroup) scroller.getChildAt(0);
    Assert.assertSame(viewLogin, itemsHolder.getChildAt(0));
    Assert.assertSame(viewSecondLogin, itemsHolder.getChildAt(1));
    Assert.assertSame(viewPick, itemsHolder.getChildAt(2));
  }
}
