package com.mailworkspace.client.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.util.List;
import java.util.function.Supplier;

import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.ActionMap;
import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.DefaultListModel;
import javax.swing.InputMap;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;

import com.mailworkspace.util.MailUiLogicUtil;
import com.mailworkspace.util.MailUiLogicUtil.EmailSuggestionApplyResult;

public class EmailAutocompletePopup {
    private static final int MAX_SUGGESTIONS = 8;
    private static final int MAX_VISIBLE_ROWS = 6;
    private static final int ROW_HEIGHT = 34;

    private static final String ACTION_UP = "mailAutocompleteUp";
    private static final String ACTION_DOWN = "mailAutocompleteDown";
    private static final String ACTION_ENTER = "mailAutocompleteEnter";
    private static final String ACTION_ESCAPE = "mailAutocompleteEscape";
    private static final String ACTION_TRIGGER = "mailAutocompleteTrigger";

    private static final KeyStroke KS_UP = KeyStroke.getKeyStroke(KeyEvent.VK_UP, 0);
    private static final KeyStroke KS_DOWN = KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, 0);
    private static final KeyStroke KS_ENTER = KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0);
    private static final KeyStroke KS_ESCAPE = KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0);
    private static final KeyStroke KS_TRIGGER = KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, InputEvent.CTRL_DOWN_MASK);

    private final JTextField targetField;
    private final Supplier<List<String>> contactsSupplier;
    private final Supplier<String> currentUserEmailSupplier;

    private final JPopupMenu popup;
    private final DefaultListModel<String> listModel;
    private final JList<String> suggestionList;
    private final JScrollPane scrollPane;
    private final MailClientGUI.RoundedPanel cardPanel;

    private boolean applyingSelection = false;
    private boolean navigationKeysBound = false;
    private Object prevUpKey;
    private Object prevDownKey;
    private Object prevEnterKey;
    private Object prevEscapeKey;

    public EmailAutocompletePopup(JTextField targetField,
                                  Supplier<List<String>> contactsSupplier,
                                  Supplier<String> currentUserEmailSupplier) {
        this.targetField = targetField;
        this.contactsSupplier = contactsSupplier;
        this.currentUserEmailSupplier = currentUserEmailSupplier;

        this.popup = new JPopupMenu();
        this.popup.setFocusable(false);
        this.popup.setOpaque(false);
        this.popup.setBorder(BorderFactory.createEmptyBorder());

        this.listModel = new DefaultListModel<>();
        this.suggestionList = new JList<>(listModel);
        this.suggestionList.setFocusable(false);
        this.suggestionList.setRequestFocusEnabled(false);
        this.suggestionList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        this.suggestionList.setFixedCellHeight(ROW_HEIGHT);
        this.suggestionList.setBackground(MailClientGUI.COL_SURFACE);
        this.suggestionList.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        this.suggestionList.setCellRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list,
                                                          Object value,
                                                          int index,
                                                          boolean isSelected,
                                                          boolean cellHasFocus) {
                String email = String.valueOf(value);
                MailClientGUI.RoundedPanel row = new MailClientGUI.RoundedPanel(
                        8,
                        isSelected ? MailClientGUI.COL_NAV_ACTIVE_BG : MailClientGUI.COL_SURFACE,
                        null
                );
                row.setLayout(new FlowLayout(FlowLayout.LEFT, 8, 6));
                row.setBorder(new EmptyBorder(0, 6, 0, 6));

                MailClientGUI.AvatarBadge badge = new MailClientGUI.AvatarBadge(email, 22);
                JLabel lblEmail = new JLabel(email);
                lblEmail.setFont(isSelected ? MailClientGUI.FONT_UI_BOLD : MailClientGUI.FONT_UI);
                lblEmail.setForeground(isSelected ? MailClientGUI.COL_NAV_ACTIVE_FG : MailClientGUI.COL_TEXT_MAIN);

                row.add(badge);
                row.add(lblEmail);
                return row;
            }
        });

        this.scrollPane = new JScrollPane(suggestionList);
        this.scrollPane.setBorder(BorderFactory.createEmptyBorder());
        this.scrollPane.setFocusable(false);
        this.scrollPane.getViewport().setBackground(MailClientGUI.COL_SURFACE);
        this.scrollPane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        this.scrollPane.getVerticalScrollBar().setUnitIncrement(14);

        this.cardPanel = new MailClientGUI.RoundedPanel(12, MailClientGUI.COL_SURFACE, MailClientGUI.COL_BORDER);
        this.cardPanel.setBorder(new EmptyBorder(5, 5, 5, 5));
        this.cardPanel.add(scrollPane, BorderLayout.CENTER);
        this.popup.add(cardPanel);

        installListeners();
    }

    private void installListeners() {
        suggestionList.addMouseMotionListener(new MouseMotionAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                int idx = suggestionList.locationToIndex(e.getPoint());
                if (idx >= 0 && idx < listModel.size()) {
                    suggestionList.setSelectedIndex(idx);
                }
            }
        });

        suggestionList.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                int idx = suggestionList.locationToIndex(e.getPoint());
                if (idx >= 0 && idx < listModel.size()) {
                    Rectangle bounds = suggestionList.getCellBounds(idx, idx);
                    if (bounds != null && bounds.contains(e.getPoint())) {
                        suggestionList.setSelectedIndex(idx);
                        commitSelectedSuggestion();
                    }
                }
            }
        });

        popup.addPopupMenuListener(new PopupMenuListener() {
            @Override
            public void popupMenuWillBecomeVisible(PopupMenuEvent e) {
                bindNavigationKeys();
            }

            @Override
            public void popupMenuWillBecomeInvisible(PopupMenuEvent e) {
                unbindNavigationKeys();
            }

            @Override
            public void popupMenuCanceled(PopupMenuEvent e) {
                unbindNavigationKeys();
            }
        });

        targetField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                scheduleRefresh(false);
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                scheduleRefresh(false);
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                scheduleRefresh(false);
            }
        });

        targetField.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                scheduleRefresh(true);
            }
        });

        targetField.addFocusListener(new FocusAdapter() {
            @Override
            public void focusLost(FocusEvent e) {
                hidePopup();
            }
        });

        InputMap inputMap = targetField.getInputMap(JComponent.WHEN_FOCUSED);
        ActionMap actionMap = targetField.getActionMap();
        inputMap.put(KS_TRIGGER, ACTION_TRIGGER);
        actionMap.put(ACTION_TRIGGER, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                updateSuggestions(true);
            }
        });

        actionMap.put(ACTION_UP, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                moveSelection(-1);
            }
        });
        actionMap.put(ACTION_DOWN, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                moveSelection(1);
            }
        });
        actionMap.put(ACTION_ENTER, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                commitSelectedSuggestion();
            }
        });
        actionMap.put(ACTION_ESCAPE, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                hidePopup();
            }
        });
    }

    private void scheduleRefresh(boolean showWhenEmptyToken) {
        if (applyingSelection) {
            return;
        }
        SwingUtilities.invokeLater(() -> {
            if (!applyingSelection && targetField.isFocusOwner() && targetField.isShowing()) {
                updateSuggestions(showWhenEmptyToken);
            }
        });
    }

    public void updateSuggestions(boolean showWhenEmptyToken) {
        if (applyingSelection || !targetField.isShowing() || !targetField.isEnabled() || !targetField.isEditable()) {
            hidePopup();
            return;
        }
        String text = targetField.getText();
        int caret = targetField.getCaretPosition();
        String self = currentUserEmailSupplier == null ? "" : currentUserEmailSupplier.get();
        List<String> contacts = contactsSupplier == null ? List.of() : contactsSupplier.get();

        String activeToken = MailUiLogicUtil.extractEmailTokenContext(text, caret).activeToken;
        if (activeToken.isEmpty() && !showWhenEmptyToken) {
            hidePopup();
            return;
        }

        List<String> matches = MailUiLogicUtil.filterEmailSuggestions(contacts, text, caret, self, MAX_SUGGESTIONS);
        if (matches.isEmpty()) {
            hidePopup();
            return;
        }

        String previousSelected = suggestionList.getSelectedValue();
        listModel.clear();
        int restoreIdx = 0;
        for (int i = 0; i < matches.size(); i++) {
            String candidate = matches.get(i);
            listModel.addElement(candidate);
            if (previousSelected != null && previousSelected.equalsIgnoreCase(candidate)) {
                restoreIdx = i;
            }
        }
        suggestionList.setSelectedIndex(restoreIdx);
        suggestionList.ensureIndexIsVisible(restoreIdx);

        int popupWidth = Math.max(250, targetField.getWidth());
        int visibleRows = Math.min(MAX_VISIBLE_ROWS, matches.size());
        int scrollHeight = visibleRows * ROW_HEIGHT + 2;
        scrollPane.setPreferredSize(new Dimension(popupWidth - 12, scrollHeight));
        cardPanel.setPreferredSize(new Dimension(popupWidth, scrollHeight + 10));
        popup.pack();

        int y = targetField.getHeight() + 2;
        try {
            Point onScreen = targetField.getLocationOnScreen();
            Rectangle screen = targetField.getGraphicsConfiguration() != null
                    ? targetField.getGraphicsConfiguration().getBounds()
                    : null;
            if (screen != null && onScreen.y + y + popup.getPreferredSize().height > screen.y + screen.height - 24) {
                int aboveY = -popup.getPreferredSize().height - 2;
                if (onScreen.y + aboveY >= screen.y) {
                    y = aboveY;
                }
            }
        } catch (Exception ignored) {
        }

        if (!popup.isVisible()) {
            popup.show(targetField, 0, y);
            bindNavigationKeys();
        } else {
            popup.setPopupSize(cardPanel.getPreferredSize());
            popup.revalidate();
            popup.repaint();
        }
        targetField.requestFocusInWindow();
    }

    private void moveSelection(int delta) {
        int size = listModel.size();
        if (!popup.isVisible() || size == 0) {
            return;
        }
        int current = suggestionList.getSelectedIndex();
        int next = current < 0 ? 0 : (current + delta + size) % size;
        suggestionList.setSelectedIndex(next);
        suggestionList.ensureIndexIsVisible(next);
    }

    private void commitSelectedSuggestion() {
        if (!popup.isVisible()) {
            return;
        }
        String chosen = suggestionList.getSelectedValue();
        if (chosen == null || chosen.isBlank()) {
            hidePopup();
            return;
        }
        applyingSelection = true;
        try {
            EmailSuggestionApplyResult res = MailUiLogicUtil.applyEmailSuggestion(
                    targetField.getText(),
                    targetField.getCaretPosition(),
                    chosen
            );
            targetField.setText(res.updatedText);
            targetField.setCaretPosition(Math.min(res.caretPosition, res.updatedText.length()));
        } finally {
            applyingSelection = false;
        }
        hidePopup();
        targetField.requestFocusInWindow();
    }

    public void hidePopup() {
        unbindNavigationKeys();
        if (popup.isVisible()) {
            popup.setVisible(false);
        }
    }

    private void bindNavigationKeys() {
        if (navigationKeysBound) {
            return;
        }
        InputMap im = targetField.getInputMap(JComponent.WHEN_FOCUSED);
        prevUpKey = im.get(KS_UP);
        prevDownKey = im.get(KS_DOWN);
        prevEnterKey = im.get(KS_ENTER);
        prevEscapeKey = im.get(KS_ESCAPE);

        im.put(KS_UP, ACTION_UP);
        im.put(KS_DOWN, ACTION_DOWN);
        im.put(KS_ENTER, ACTION_ENTER);
        im.put(KS_ESCAPE, ACTION_ESCAPE);
        navigationKeysBound = true;
    }

    private void unbindNavigationKeys() {
        if (!navigationKeysBound) {
            return;
        }
        InputMap im = targetField.getInputMap(JComponent.WHEN_FOCUSED);
        restoreKey(im, KS_UP, prevUpKey);
        restoreKey(im, KS_DOWN, prevDownKey);
        restoreKey(im, KS_ENTER, prevEnterKey);
        restoreKey(im, KS_ESCAPE, prevEscapeKey);
        navigationKeysBound = false;
    }

    private void restoreKey(InputMap im, KeyStroke ks, Object prev) {
        if (prev == null) {
            im.remove(ks);
        } else {
            im.put(ks, prev);
        }
    }

    public boolean isPopupVisible() {
        return popup.isVisible();
    }

    public Action getEnterAction() {
        return targetField.getActionMap().get(ACTION_ENTER);
    }

    public Color getPopupBorderColor() {
        return MailClientGUI.COL_BORDER;
    }
}
